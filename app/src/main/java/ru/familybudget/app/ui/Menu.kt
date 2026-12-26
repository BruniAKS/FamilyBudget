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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Percent
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.Autorenew
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ru.familybudget.app.BuildConfig
import ru.familybudget.app.data.AppLanguage
import ru.familybudget.app.data.BackupManager
import ru.familybudget.app.data.BudgetMode
import ru.familybudget.app.data.BudgetRepository
import ru.familybudget.app.data.PanelMode
import ru.familybudget.app.data.ButtonShape
import ru.familybudget.app.data.CurrencyOption
import ru.familybudget.app.data.Ledger
import ru.familybudget.app.data.Session
import ru.familybudget.app.data.SettingsStore
import ru.familybudget.app.data.ThemeMode
import ru.familybudget.app.data.YandexDisk
import ru.familybudget.app.ui.theme.LocalPalette
import ru.familybudget.core.exporting.CsvExport
import ru.familybudget.core.exporting.ExportRow
import ru.familybudget.core.exporting.XlsxExport
import ru.familybudget.core.model.OperationType
import java.io.File
import java.nio.charset.StandardCharsets
import java.time.LocalDate
import javax.inject.Inject

// ============================================================================
// 1. КОРНЕВОЕ МЕНЮ (3 чётких раздела: Настройки / Параметры учёта / Бэкапы)
// ============================================================================

@Composable
fun MenuRoute(
    onSettings: () -> Unit,
    onAccountingParams: () -> Unit,
    onBackups: () -> Unit,
    onStyle: () -> Unit,
    onAutopay: () -> Unit,
    onCategories: () -> Unit,
    onCharts: () -> Unit,
    onImport: () -> Unit,
    onAccounts: () -> Unit,
) {
    val palette = LocalPalette.current
    WorkspacePanels(primary = {
        Text("Меню", fontSize = 24.sp, color = palette.ink, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(vertical = 8.dp))
        MenuBlockHeader("Управление")
        MenuBlockCard {
            MenuNavRow(Icons.Outlined.GridView, "Статьи расходов и доходов", onClick = onCategories)
            MenuNavRow(Icons.Outlined.Autorenew, "Автоплатежи", onClick = onAutopay)
            MenuNavRow(Icons.Outlined.Percent, "Счета и кредиты", onClick = onAccounts)
        }
        MenuBlockHeader("Настройки")
        MenuBlockCard {
            if (!LocalSplit.current) MenuNavRow(Icons.Outlined.Palette, "Оформление", onClick = onStyle)
            MenuNavRow(Icons.Outlined.FileDownload, "Импорт выписки", onClick = onImport)
            MenuNavRow(Icons.Outlined.Backup, "Резервные копии и экспорт", onClick = onBackups)
            MenuNavRow(Icons.Outlined.Settings, "Настройки приложения", onClick = onSettings)
        }
    }, secondary = { if (LocalSplit.current) AppearanceControls() })
}

@Composable
internal fun AppearancePage(onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().background(LocalPalette.current.page)) {
        EditModalHeader(title = "Оформление", onSave = onBack, onCancel = onBack)
        Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) { AppearanceControls(false) }
    }
}

@Composable
private fun AppearanceControls(title: Boolean = true) {
    val vm: NewSettingsViewModel = hiltViewModel()
    val scale by vm.fontScale.collectAsState(1f)
    val theme by vm.theme.collectAsState(ThemeMode.SYSTEM)
    val amoled by vm.amoledBlack.collectAsState(false)
    val shape by vm.buttonShape.collectAsState(ButtonShape.SQUARE)
    val palette = LocalPalette.current
    if (title) Text("Оформление", color = palette.ink, fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp, modifier = Modifier.padding(vertical = 6.dp))
    MenuBlockHeader("Панели на широком экране")
    SegmentedToggleRow(listOf(PanelMode.AUTO to "Авто", PanelMode.SINGLE to "Одна", PanelMode.DOUBLE to "Две"), LocalPanelMode.current) { vm.setPanels(it) }
    MenuBlockHeader("Тема")
    SegmentedToggleRow(listOf(ThemeMode.LIGHT to "Светлая", ThemeMode.DARK to "Тёмная", ThemeMode.SYSTEM to "Системная"), theme) {
        vm.setAppearance(it, false)
    }
    if (theme == ThemeMode.DARK) RadioSelectRow("Чёрный фон AMOLED", amoled) { vm.setAppearance(theme, !amoled) }
    MenuBlockHeader("Размер текста")
    SegmentedToggleRow(listOf(0.9f to "Мелкий", 1f to "Средний", 1.15f to "Крупный"), scale) { vm.setFontScale(it) }
    MenuBlockHeader("Форма кнопок")
    SegmentedToggleRow(listOf(ButtonShape.SQUARE to "Скруглённые", ButtonShape.ROUND to "Круглые"), shape) { vm.setButtonShape(it) }
    MenuBlockHeader("Предпросмотр")
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf("7", "8", "9", "+").forEach { CalcKey(it, Modifier.weight(1f)) }
    }
}

@Composable
fun MenuPreview() = MenuBody({}, {}, {})

@Composable
fun MenuBody(
    onSettings: () -> Unit,
    onAccountingParams: () -> Unit,
    onBackups: () -> Unit,
) {
    val palette = LocalPalette.current
    Column(
        Modifier
            .fillMaxSize()
            .background(palette.page)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
    ) {
        Text(
            "Меню",
            color = palette.ink,
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 16.dp),
        )
        MenuSectionCard(
            icon = Icons.Outlined.Settings,
            iconBg = Color(0xFF4F7CAC),
            title = "Настройки",
            subtitle = "Семейный бюджет, профиль, оформление, шрифт, кнопки, звуки, валюта, язык и помощь",
            onClick = onSettings,
        )
        Spacer(Modifier.height(12.dp))
        MenuSectionCard(
            icon = Icons.Outlined.Tune,
            iconBg = Color(0xFF3E8E6E),
            title = "Параметры учёта",
            subtitle = "Счета, категории расходов и доходов, автоплатежи, импорт выписки и графики",
            onClick = onAccountingParams,
        )
        Spacer(Modifier.height(12.dp))
        MenuSectionCard(
            icon = Icons.Outlined.Backup,
            iconBg = Color(0xFFC97B3A),
            title = "Бэкапы",
            subtitle = "Сохранение и восстановление, облачные диски, импорт и экспорт .csv / .xlsx",
            onClick = onBackups,
        )
    }
}

@Composable
private fun MenuSectionCard(
    icon: ImageVector,
    iconBg: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    val palette = LocalPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(palette.card)
            .clickable(onClick = onClick)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(iconBg.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = iconBg, modifier = Modifier.size(24.dp))
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 14.dp),
        ) {
            Text(title, color = palette.ink, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(3.dp))
            Text(subtitle, color = palette.muted, fontSize = 12.sp, lineHeight = 16.sp)
        }
        Icon(Icons.Outlined.ChevronRight, contentDescription = null, tint = palette.muted)
    }
}

// ============================================================================
// 2. НАСТРОЙКИ (полностью по таблице «Структура Меню.xlsx»)
// ============================================================================

@HiltViewModel
class NewSettingsViewModel @Inject constructor(
    val settings: SettingsStore,
) : ViewModel() {
    val budgetMode = settings.budgetMode
    val profileName = settings.profileName
    val theme = settings.theme
    val amoledBlack = settings.amoledBlack
    val fontScale = settings.fontScale
    fun setPanels(mode: PanelMode) = viewModelScope.launch { settings.setPanelMode(mode) }
    val buttonShape = settings.buttonShape
    val soundsEnabled = settings.soundsEnabled
    val currency = settings.currency
    val language = settings.language

    fun setBudgetMode(mode: BudgetMode) = viewModelScope.launch { settings.setBudgetMode(mode) }
    fun setProfileName(name: String) = viewModelScope.launch { settings.setProfileName(name) }
    fun setAppearance(mode: ThemeMode, amoled: Boolean) = viewModelScope.launch {
        settings.setTheme(mode)
        settings.setAmoledBlack(amoled)
    }
    fun setFontScale(scale: Float) = viewModelScope.launch { settings.setFontScale(scale) }
    fun setButtonShape(shape: ButtonShape) = viewModelScope.launch { settings.setButtonShape(shape) }
    fun setSoundsEnabled(enabled: Boolean) = viewModelScope.launch { settings.setSoundsEnabled(enabled) }
    fun setCurrency(code: String) = viewModelScope.launch { settings.setCurrency(code) }
    fun setLanguage(lang: AppLanguage) = viewModelScope.launch { settings.setLanguage(lang) }
}

@Composable
fun NewSettingsRoute(onBack: () -> Unit) {
    val vm: NewSettingsViewModel = hiltViewModel()
    val budgetMode by vm.budgetMode.collectAsState(BudgetMode.PERSONAL)
    val profileName by vm.profileName.collectAsState("Основной профиль")
    val theme by vm.theme.collectAsState(ThemeMode.SYSTEM)
    val amoled by vm.amoledBlack.collectAsState(false)
    val fontScale by vm.fontScale.collectAsState(1f)
    val buttonShape by vm.buttonShape.collectAsState(ButtonShape.SQUARE)
    val sounds by vm.soundsEnabled.collectAsState(true)
    val currency by vm.currency.collectAsState("RUB")
    val language by vm.language.collectAsState(AppLanguage.RU)

    NewSettingsBody(
        budgetMode = budgetMode,
        profileName = profileName,
        theme = theme,
        amoled = amoled,
        fontScale = fontScale,
        buttonShape = buttonShape,
        soundsEnabled = sounds,
        currencyCode = currency,
        language = language,
        onBack = onBack,
        onBudgetMode = vm::setBudgetMode,
        onProfileName = vm::setProfileName,
        onAppearance = vm::setAppearance,
        onFontScale = vm::setFontScale,
        onButtonShape = vm::setButtonShape,
        onSounds = vm::setSoundsEnabled,
        onCurrency = vm::setCurrency,
        onLanguage = vm::setLanguage,
    )
}

@Composable
fun NewSettingsPreview() {
    NewSettingsBody(
        budgetMode = BudgetMode.PERSONAL,
        profileName = "Основной профиль",
        theme = ThemeMode.DARK,
        amoled = false,
        fontScale = 1f,
        buttonShape = ButtonShape.ROUND,
        soundsEnabled = true,
        currencyCode = "RUB",
        language = AppLanguage.RU,
        onBack = {},
        onBudgetMode = {},
        onProfileName = {},
        onAppearance = { _, _ -> },
        onFontScale = {},
        onButtonShape = {},
        onSounds = {},
        onCurrency = {},
        onLanguage = {},
    )
}

@Composable
fun NewSettingsBody(
    budgetMode: BudgetMode,
    profileName: String,
    theme: ThemeMode,
    amoled: Boolean,
    fontScale: Float,
    buttonShape: ButtonShape,
    soundsEnabled: Boolean,
    currencyCode: String,
    language: AppLanguage,
    onBack: () -> Unit,
    onBudgetMode: (BudgetMode) -> Unit,
    onProfileName: (String) -> Unit,
    onAppearance: (ThemeMode, Boolean) -> Unit,
    onFontScale: (Float) -> Unit,
    onButtonShape: (ButtonShape) -> Unit,
    onSounds: (Boolean) -> Unit,
    onCurrency: (String) -> Unit,
    onLanguage: (AppLanguage) -> Unit,
) {
    val palette = LocalPalette.current
    var editProfile by remember { mutableStateOf(false) }
    var draftProfile by remember { mutableStateOf(profileName) }
    var pickCurrency by remember { mutableStateOf(false) }
    var showAbout by remember { mutableStateOf(false) }
    var showFaq by remember { mutableStateOf(false) }

    val selectedCurrency = SettingsStore.CURRENCIES.firstOrNull { it.code == currencyCode }
        ?: SettingsStore.CURRENCIES.first()

    Column(
        Modifier
            .fillMaxSize()
            .background(palette.page)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
    ) {
        Text(
            "‹ Настройки",
            color = palette.ink,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier
                .clickable(onClick = onBack)
                .padding(bottom = 14.dp),
        )

        // 1. Семейный бюджет
        MenuBlockHeader("Семейный бюджет")
        MenuBlockCard {
            SegmentedToggleRow(
                options = listOf(BudgetMode.PERSONAL to "Личный", BudgetMode.SHARED to "Совместный"),
                selected = budgetMode,
                onSelect = onBudgetMode,
            )
            if (budgetMode == BudgetMode.SHARED) {
                Text(
                    "Облачная синхронизация между участниками заработает после подключения Firebase.",
                    color = palette.muted,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        }

        // 2. Профиль
        MenuBlockHeader("Профиль")
        MenuBlockCard {
            MenuNavRow(
                icon = Icons.Outlined.Person,
                title = "Название",
                value = profileName,
                onClick = {
                    draftProfile = profileName
                    editProfile = true
                },
            )
        }

        // 3. Оформление (4 варианта: Светлая / Тёмная / AMOLED Black / Как в системе)
        MenuBlockHeader("Оформление")
        MenuBlockCard {
            val currentAppearance = when {
                theme == ThemeMode.LIGHT -> 0
                theme == ThemeMode.DARK && !amoled -> 1
                theme == ThemeMode.DARK && amoled -> 2
                else -> 3
            }
            val appearances = listOf(
                Triple(0, "Светлая", ThemeMode.LIGHT to false),
                Triple(1, "Тёмная", ThemeMode.DARK to false),
                Triple(2, "AMOLED Black", ThemeMode.DARK to true),
                Triple(3, "Как в системе", ThemeMode.SYSTEM to false),
            )
            appearances.forEachIndexed { idx, (id, label, target) ->
                if (idx > 0) HorizontalDivider(color = palette.line, modifier = Modifier.padding(vertical = 4.dp))
                RadioSelectRow(
                    label = label,
                    selected = currentAppearance == id,
                    onClick = { onAppearance(target.first, target.second) },
                )
            }
        }

        // 4. Размер шрифта (Мелкий / Средний / Крупный)
        MenuBlockHeader("Размер шрифта")
        MenuBlockCard {
            val fontOptions = listOf(0.9f to "Мелкий", 1.0f to "Средний", 1.15f to "Крупный")
            val activeScale = fontOptions.minBy { kotlin.math.abs(it.first - fontScale) }.first
            SegmentedToggleRow(
                options = fontOptions,
                selected = activeScale,
                onSelect = onFontScale,
            )
        }

        // 5. Стиль и оформление (Кнопки: Скруглённые / Круглые)
        MenuBlockHeader("Стиль и оформление")
        MenuBlockCard {
            Text("Кнопки", color = palette.muted, fontSize = 12.sp, modifier = Modifier.padding(bottom = 8.dp))
            SegmentedToggleRow(
                options = listOf(ButtonShape.SQUARE to "Скруглённые", ButtonShape.ROUND to "Круглые"),
                selected = buttonShape,
                onSelect = onButtonShape,
            )
        }

        // 6. Звуки (Вкл / Откл)
        MenuBlockHeader("Звуки")
        MenuBlockCard {
            SegmentedToggleRow(
                options = listOf(true to "Вкл", false to "Откл"),
                selected = soundsEnabled,
                onSelect = onSounds,
            )
        }

        // 7. Валюта
        MenuBlockHeader("Валюта")
        MenuBlockCard {
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Outlined.AccountBalance, contentDescription = null, tint = palette.ink, modifier = Modifier.size(20.dp))
                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Валюта учёта", color = palette.ink, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "Скоро",
                            color = palette.muted,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(palette.muted.copy(alpha = 0.16f))
                                .padding(horizontal = 7.dp, vertical = 2.dp),
                        )
                    }
                    Text(
                        "Смена валюты учёта появится в следующем обновлении, сейчас учёт ведётся в ₽",
                        color = palette.muted,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
                Text("₽ RUB", color = palette.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 8.dp))
            }
        }

        // 8. Язык (Рус / Eng)
        MenuBlockHeader("Язык")
        MenuBlockCard {
            SegmentedToggleRow(
                options = listOf(AppLanguage.RU to "Рус", AppLanguage.EN to "Eng"),
                selected = language,
                onSelect = onLanguage,
            )
            if (language == AppLanguage.EN) {
                Text(
                    "Полный перевод интерфейса появится в следующем обновлении.",
                    color = palette.muted,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        }

        // 9. Помощь
        MenuBlockHeader("Помощь")
        MenuBlockCard {
            MenuNavRow(
                icon = Icons.Outlined.Info,
                title = "О программе",
                value = "v${BuildConfig.VERSION_NAME}",
                onClick = { showAbout = true },
            )
            HorizontalDivider(color = palette.line, modifier = Modifier.padding(vertical = 8.dp))
            MenuNavRow(
                icon = Icons.Outlined.HelpOutline,
                title = "Вопросы и ответы",
                value = "",
                onClick = { showFaq = true },
            )
        }
        Spacer(Modifier.height(24.dp))
    }

    if (editProfile) {
        FullScreenEditDialog(
            title = "Название профиля",
            canSave = draftProfile.isNotBlank(),
            onDismiss = { editProfile = false },
            onSave = {
                onProfileName(draftProfile)
                editProfile = false
            },
        ) {
            OutlinedTextField(
                value = draftProfile,
                onValueChange = { draftProfile = it },
                label = { Text("Название") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }

    if (pickCurrency) {
        var tempCurrency by remember { mutableStateOf(currencyCode) }
        FullScreenEditDialog(
            title = "Валюта учёта",
            onDismiss = { pickCurrency = false },
            onSave = {
                onCurrency(tempCurrency)
                pickCurrency = false
            },
        ) {
            SettingsStore.CURRENCIES.forEachIndexed { idx, opt ->
                if (idx > 0) HorizontalDivider(color = palette.line, modifier = Modifier.padding(vertical = 4.dp))
                RadioSelectRow(
                    label = "${opt.symbol} ${opt.code} — ${opt.title}",
                    selected = tempCurrency == opt.code,
                    onClick = { tempCurrency = opt.code },
                )
            }
        }
    }

    if (showAbout) {
        AlertDialog(
            onDismissRequest = { showAbout = false },
            title = { Text("Family Budget ${BuildConfig.VERSION_NAME}") },
            text = {
                Text(
                    "Приложение для личного и семейного учёта расходов, доходов, капитала, резервного фонда и кредитов.\n\n" +
                        "Все данные хранятся локально на вашем устройстве. Бэкапы можно сохранять в файл, на Яндекс Диск или экспортировать в CSV и Excel (.xlsx).",
                )
            },
            confirmButton = { TextButton(onClick = { showAbout = false }) { Text("Закрыть") } },
        )
    }

    if (showFaq) {
        AlertDialog(
            onDismissRequest = { showFaq = false },
            title = { Text("Вопросы и ответы") },
            text = {
                Text(
                    "• Чем «Резервный фонд» отличается от «Денежных средств»?\n" +
                        "В «Денежные средства» входят оперативные счета и наличные на текущие траты. В «Резервный фонд» — вклады, инвестиции, валюта и накопления. Корзину можно выбрать в карточке каждого счёта.\n\n" +
                        "• Как настроить иконку и цвет категории или счёта?\n" +
                        "Откройте редактирование статьи или счёта, нажмите на значок иконки, выберите цвет и прокрутите каталог иконок. Подтвердите выбор галочкой ✓ в правом верхнем углу.\n\n" +
                        "• Как перенести данные на другой телефон?\n" +
                        "Меню → Бэкапы → Сохранить в файл (полный бэкап) или Экспорт в .csv / .xlsx.",
                )
            },
            confirmButton = { TextButton(onClick = { showFaq = false }) { Text("Понятно") } },
        )
    }
}

// ============================================================================
// 3. ПАРАМЕТРЫ УЧЁТА (Статьи и категории / Автоплатежи / Импорт выписки / Графики)
// ============================================================================

@Composable
fun AccountingParamsRoute(
    onBack: () -> Unit,
    onAccounts: () -> Unit,
    onExpenseCategories: () -> Unit,
    onIncomeCategories: () -> Unit,
    onAutopay: () -> Unit,
    onImportBank: (String) -> Unit,
    onCharts: (Int) -> Unit,
) {
    AccountingParamsBody(
        onBack = onBack,
        onAccounts = onAccounts,
        onExpenseCategories = onExpenseCategories,
        onIncomeCategories = onIncomeCategories,
        onAutopay = onAutopay,
        onImportBank = onImportBank,
        onCharts = onCharts,
    )
}

@Composable
fun AccountingParamsPreview() {
    AccountingParamsBody({}, {}, {}, {}, {}, {}, {})
}

@Composable
fun AccountingParamsBody(
    onBack: () -> Unit,
    onAccounts: () -> Unit,
    onExpenseCategories: () -> Unit,
    onIncomeCategories: () -> Unit,
    onAutopay: () -> Unit,
    onImportBank: (String) -> Unit,
    onCharts: (Int) -> Unit,
) {
    val palette = LocalPalette.current
    Column(
        Modifier
            .fillMaxSize()
            .background(palette.page)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
    ) {
        Text(
            "‹ Параметры учёта",
            color = palette.ink,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier
                .clickable(onClick = onBack)
                .padding(bottom = 14.dp),
        )

        // Блок 1: Статьи и категории
        MenuBlockHeader("Статьи и категории")
        MenuBlockCard {
            MenuNavRow(
                icon = Icons.Outlined.AccountBalance,
                title = "Счета",
                subtitle = "Редактирование и добавление счетов",
                value = "",
                onClick = onAccounts,
            )
            HorizontalDivider(color = palette.line, modifier = Modifier.padding(vertical = 8.dp))
            MenuNavRow(
                icon = Icons.Outlined.Tune,
                title = "Расходы",
                subtitle = "Редактирование, добавление и удаление категорий",
                value = "",
                onClick = onExpenseCategories,
            )
            HorizontalDivider(color = palette.line, modifier = Modifier.padding(vertical = 8.dp))
            MenuNavRow(
                icon = Icons.Outlined.Tune,
                title = "Доходы",
                subtitle = "Редактирование, добавление и удаление категорий",
                value = "",
                onClick = onIncomeCategories,
            )
        }

        // Блок 2: Автоплатежи
        MenuBlockHeader("Автоплатежи")
        MenuBlockCard {
            MenuNavRow(
                icon = Icons.Outlined.Autorenew,
                title = "Автоплатежи",
                subtitle = "Регулярные списания, календарь и подтверждения",
                value = "",
                onClick = onAutopay,
            )
        }

        // Блок 3: Импорт выписки (список банков)
        MenuBlockHeader("Импорт выписки")
        MenuBlockCard {
            val banks = listOf(
                Triple("ВТБ", "Выписка PDF / CSV", true),
                Triple("Т-Банк", "CSV операций и справка PDF", true),
                Triple("Сбер", "Импорт выписки", false),
                Triple("Альфа-Банк", "Импорт выписки", false),
                Triple("Газпромбанк", "Импорт выписки", false),
                Triple("Райффайзенбанк", "Импорт выписки", false),
            )
            banks.forEachIndexed { idx, (name, sub, active) ->
                if (idx > 0) HorizontalDivider(color = palette.line, modifier = Modifier.padding(vertical = 8.dp))
                ProviderRow(
                    icon = Icons.Outlined.Description,
                    title = name,
                    subtitle = sub,
                    enabled = active,
                    onClick = { if (active) onImportBank(name) },
                )
            }
        }

        // Блок 4: Графики (6 / 12 мес)
        MenuBlockHeader("Графики")
        MenuBlockCard {
            MenuNavRow(
                icon = Icons.Outlined.BarChart,
                title = "Расходы",
                value = "6 / 12 мес",
                onClick = { onCharts(0) },
            )
            HorizontalDivider(color = palette.line, modifier = Modifier.padding(vertical = 8.dp))
            MenuNavRow(
                icon = Icons.Outlined.BarChart,
                title = "Доходы",
                value = "6 / 12 мес",
                onClick = { onCharts(1) },
            )
            HorizontalDivider(color = palette.line, modifier = Modifier.padding(vertical = 8.dp))
            MenuNavRow(
                icon = Icons.Outlined.BarChart,
                title = "Расходы vs. Доходы",
                value = "6 / 12 мес",
                onClick = { onCharts(2) },
            )
        }
        Spacer(Modifier.height(24.dp))
    }
}

// ============================================================================
// 4. БЭКАПЫ (Файл / Облачные диски / Импорт .csv .xlsx / Экспорт .csv .xlsx)
// ============================================================================

@HiltViewModel
class BackupsViewModel @Inject constructor(
    private val backup: BackupManager,
    private val yandex: YandexDisk,
    private val repo: BudgetRepository,
    val session: Session,
) : ViewModel() {

    fun createBackup(onReady: (File) -> Unit, onError: (String) -> Unit) = viewModelScope.launch {
        runCatching { withContext(Dispatchers.IO) { backup.create() } }
            .onSuccess(onReady)
            .onFailure { onError(it.message ?: "Не удалось создать бэкап") }
    }

    fun restoreBackup(uri: android.net.Uri, onDone: (String) -> Unit) = viewModelScope.launch {
        runCatching { withContext(Dispatchers.IO) { backup.restore(uri) } }
            .onSuccess { onDone("Бэкап восстановлен") }
            .onFailure { onDone(it.message ?: "Не удалось восстановить бэкап") }
    }

    fun uploadYandex(file: File, onDone: (String) -> Unit) = viewModelScope.launch {
        val msg = runCatching {
            withContext(Dispatchers.IO) {
                yandex.upload(file.name, file.readBytes(), SettingsStore.BACKUP_FOLDER)
            }
        }.fold(
            { "Загружено на Яндекс Диск (${SettingsStore.BACKUP_FOLDER})" },
            { it.message ?: "Ошибка загрузки на Яндекс Диск" },
        )
        onDone(msg)
    }

    fun buildExportRows(ledger: Ledger): List<ExportRow> {
        val accounts = ledger.accounts.associateBy { it.id }
        val categories = ledger.categories.associateBy { it.id }
        val members = ledger.members.associateBy { it.id }
        return ledger.operations.map { op ->
            val signed = when (op.type) {
                OperationType.EXPENSE -> -op.amountKopecks
                else -> op.amountKopecks
            }
            ExportRow(
                date = op.date,
                type = op.type,
                signedKopecks = signed,
                currency = accounts[op.accountId]?.currency ?: "RUB",
                category = categories[op.categoryId]?.name.orEmpty(),
                account = accounts[op.accountId]?.name.orEmpty(),
                counterAccount = accounts[op.toAccountId]?.name.orEmpty(),
                member = members[op.memberId]?.displayName.orEmpty(),
                comment = op.comment,
                status = CsvExport.statusName(op.status.name.lowercase()),
                source = CsvExport.sourceName(op.source.name.lowercase()),
            )
        }
    }

    fun importCsv(bytes: ByteArray, onDone: (String) -> Unit) = viewModelScope.launch {
        runCatching {
            withContext(Dispatchers.IO) {
                val text = bytes.toString(StandardCharsets.UTF_8)
                val rows = XlsxExport.parseCsvRows(text)
                repo.importTableRows(rows)
            }
        }.onSuccess { count ->
            onDone(if (count > 0) "Импортировано операций из CSV: $count" else "Новых операций в CSV не найдено")
        }.onFailure {
            onDone("Ошибка импорта CSV: ${it.message ?: "неизвестный формат"}")
        }
    }

    fun importXlsx(bytes: ByteArray, onDone: (String) -> Unit) = viewModelScope.launch {
        runCatching {
            withContext(Dispatchers.IO) {
                val rows = XlsxExport.parseRows(bytes)
                repo.importTableRows(rows)
            }
        }.onSuccess { count ->
            onDone(if (count > 0) "Импортировано операций из XLSX: $count" else "Новых операций в XLSX не найдено")
        }.onFailure {
            onDone("Ошибка импорта XLSX: ${it.message ?: "неизвестный формат"}")
        }
    }
}

@Composable
fun BackupsRoute(onBack: () -> Unit, onMessage: (String) -> Unit) {
    val vm: BackupsViewModel = hiltViewModel()
    val ledger by vm.session.ledger.collectAsState()
    val context = LocalContext.current
    var pendingBackup by remember { mutableStateOf<File?>(null) }
    var confirmRestore by remember { mutableStateOf<android.net.Uri?>(null) }

    fun shareFile(file: File, mime: String, title: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, title))
    }

    val openBackup = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) confirmRestore = uri
    }
    val openCsv = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            if (bytes != null) vm.importCsv(bytes, onMessage) else onMessage("Не удалось прочитать файл")
        }
    }
    val openXlsx = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            if (bytes != null) vm.importXlsx(bytes, onMessage) else onMessage("Не удалось прочитать файл")
        }
    }

    BackupsBody(
        onBack = onBack,
        onSaveFile = {
            vm.createBackup(
                onReady = { file ->
                    pendingBackup = file
                    shareFile(file, "application/zip", "Сохранить бэкап")
                },
                onError = onMessage,
            )
        },
        onRestoreFile = {
            openBackup.launch(arrayOf("application/zip", "application/octet-stream", "*/*"))
        },
        onUploadYandex = {
            pendingBackup?.let { vm.uploadYandex(it, onMessage) }
                ?: vm.createBackup(
                    onReady = { file ->
                        pendingBackup = file
                        vm.uploadYandex(file, onMessage)
                    },
                    onError = onMessage,
                )
        },
        onImportCsv = { openCsv.launch(arrayOf("text/csv", "text/comma-separated-values", "text/*", "*/*")) },
        onImportXlsx = {
            openXlsx.launch(
                arrayOf(
                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                    "application/octet-stream",
                    "*/*",
                ),
            )
        },
        onExportCsv = {
            val rows = vm.buildExportRows(ledger)
            val file = File(context.cacheDir, "family-budget-${LocalDate.now()}.csv")
            file.writeText(CsvExport.render(rows), StandardCharsets.UTF_8)
            shareFile(file, "text/csv", "Экспорт CSV")
        },
        onExportXlsx = {
            val rows = vm.buildExportRows(ledger)
            val file = File(context.cacheDir, "family-budget-${LocalDate.now()}.xlsx")
            file.writeBytes(XlsxExport.render(rows))
            shareFile(file, "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", "Экспорт XLSX")
        },
    )

    confirmRestore?.let { uri ->
        AlertDialog(
            onDismissRequest = { confirmRestore = null },
            title = { Text("Восстановить бэкап?") },
            text = { Text("Текущие данные на этом устройстве будут заменены данными из файла.") },
            confirmButton = {
                TextButton(onClick = { vm.restoreBackup(uri, onMessage); confirmRestore = null }) {
                    Text("Восстановить")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmRestore = null }) { Text("Отмена") }
            },
        )
    }
}

@Composable
fun BackupsPreview() {
    BackupsBody({}, {}, {}, {}, {}, {}, {}, {})
}

@Composable
fun BackupsBody(
    onBack: () -> Unit,
    onSaveFile: () -> Unit,
    onRestoreFile: () -> Unit,
    onUploadYandex: () -> Unit,
    onImportCsv: () -> Unit,
    onImportXlsx: () -> Unit,
    onExportCsv: () -> Unit,
    onExportXlsx: () -> Unit,
) {
    val palette = LocalPalette.current
    Column(
        Modifier
            .fillMaxSize()
            .background(palette.page)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
    ) {
        Text(
            "‹ Бэкапы",
            color = palette.ink,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier
                .clickable(onClick = onBack)
                .padding(bottom = 14.dp),
        )

        // Блок 1: Файл бэкапа
        MenuBlockHeader("Файл бэкапа")
        MenuBlockCard {
            MenuNavRow(
                icon = Icons.Outlined.FileDownload,
                title = "Сохранить в файл",
                subtitle = "Создать полную резервную копию (.zip)",
                value = "",
                onClick = onSaveFile,
            )
            HorizontalDivider(color = palette.line, modifier = Modifier.padding(vertical = 8.dp))
            MenuNavRow(
                icon = Icons.Outlined.FileUpload,
                title = "Восстановить из файла",
                subtitle = "Загрузить резервную копию с устройства",
                value = "",
                onClick = onRestoreFile,
            )
        }

        // Блок 2: Загрузить на облачный диск
        MenuBlockHeader("Загрузить на облачный диск")
        MenuBlockCard {
            val clouds = listOf(
                Triple("Яндекс Диск", "Папка: ${SettingsStore.BACKUP_FOLDER}", true),
                Triple("Google Диск", "Облачное хранилище", false),
                Triple("OneDrive", "Облачное хранилище", false),
                Triple("iCloud / WebDAV", "Облачное хранилище", false),
            )
            clouds.forEachIndexed { idx, (name, sub, active) ->
                if (idx > 0) HorizontalDivider(color = palette.line, modifier = Modifier.padding(vertical = 8.dp))
                ProviderRow(
                    icon = Icons.Outlined.CloudUpload,
                    title = name,
                    subtitle = sub,
                    enabled = active,
                    onClick = { if (active) onUploadYandex() },
                )
            }
        }

        // Блок 3: Импорт (данных с другого устройства)
        MenuBlockHeader("Импорт (данных с другого устройства)")
        MenuBlockCard {
            MenuNavRow(
                icon = Icons.Outlined.FileUpload,
                title = "Импорт .csv",
                subtitle = "Загрузить таблицу операций из CSV",
                value = ".csv",
                onClick = onImportCsv,
            )
            HorizontalDivider(color = palette.line, modifier = Modifier.padding(vertical = 8.dp))
            MenuNavRow(
                icon = Icons.Outlined.FileUpload,
                title = "Импорт .xlsx",
                subtitle = "Загрузить таблицу операций из Excel",
                value = ".xlsx",
                onClick = onImportXlsx,
            )
        }

        // Блок 4: Экспорт (данных на другие устройства)
        MenuBlockHeader("Экспорт (данных на другие устройства)")
        MenuBlockCard {
            MenuNavRow(
                icon = Icons.Outlined.FileDownload,
                title = "Экспорт .csv",
                subtitle = "Выгрузить все операции в формате CSV",
                value = ".csv",
                onClick = onExportCsv,
            )
            HorizontalDivider(color = palette.line, modifier = Modifier.padding(vertical = 8.dp))
            MenuNavRow(
                icon = Icons.Outlined.FileDownload,
                title = "Экспорт .xlsx",
                subtitle = "Выгрузить все операции в формате Excel",
                value = ".xlsx",
                onClick = onExportXlsx,
            )
        }
        Spacer(Modifier.height(24.dp))
    }
}

// ============================================================================
// Общие визуальные компоненты для экранов Меню
// ============================================================================

@Composable
private fun MenuBlockHeader(title: String) {
    val palette = LocalPalette.current
    Text(
        text = title,
        color = palette.muted,
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(start = 4.dp, top = 14.dp, bottom = 6.dp),
    )
}

@Composable
private fun MenuBlockCard(content: @Composable ColumnScope.() -> Unit) {
    val palette = LocalPalette.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(palette.card)
            .padding(14.dp),
        content = content,
    )
}

@Composable
private fun MenuNavRow(
    icon: ImageVector,
    title: String,
    subtitle: String = "",
    value: String = "",
    onClick: () -> Unit,
) {
    val palette = LocalPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp).clickable(onClick = onClick)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val tint = readableTint(PaletteColors.colorFor(title.length % 8, palette.dark), palette.card, palette.ink)
        Box(Modifier.size(36.dp).clip(RoundedCornerShape(12.dp)).background(tint.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = palette.ink, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            if (subtitle.isNotBlank()) {
                Text(subtitle, color = palette.muted, fontSize = 12.sp)
            }
        }
        if (value.isNotBlank()) {
            Text(value, color = palette.muted, fontSize = 13.sp, modifier = Modifier.padding(end = 4.dp))
        }
        Icon(Icons.Outlined.ChevronRight, contentDescription = null, tint = palette.muted, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun ProviderRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val palette = LocalPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = if (enabled) palette.ink else palette.muted.copy(alpha = 0.55f),
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                title,
                color = if (enabled) palette.ink else palette.muted,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
            )
            Text(subtitle, color = palette.muted, fontSize = 12.sp)
        }
        if (enabled) {
            Icon(Icons.Outlined.ChevronRight, contentDescription = null, tint = palette.muted, modifier = Modifier.size(18.dp))
        } else {
            Text(
                "Скоро",
                color = palette.muted,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(palette.page)
                    .padding(horizontal = 8.dp, vertical = 3.dp),
            )
        }
    }
}

@Composable
private fun <T> SegmentedToggleRow(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
) {
    val palette = LocalPalette.current
    BoxWithConstraints(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(palette.card).padding(4.dp)) {
        val perLine = if (maxWidth.value / LocalDensity.current.fontScale < options.size * 90f) 1 else options.size
        Column {
            options.chunked(perLine).forEach { row ->
                Row(Modifier.fillMaxWidth()) {
                    row.forEach { (value, label) ->
                        val on = value == selected
                        Box(Modifier.weight(1f).heightIn(min = 48.dp).clip(RoundedCornerShape(12.dp))
                            .background(if (on) palette.navSelected else palette.card)
                            .selectable(on, role = Role.RadioButton, onClick = { onSelect(value) })
                            .padding(4.dp), contentAlignment = Alignment.Center) {
                            Text(label, color = if (on) palette.navSelectedInk else palette.ink, fontSize = 13.sp,
                                fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RadioSelectRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val palette = LocalPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            color = palette.ink,
            fontSize = 15.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            modifier = Modifier.weight(1f),
        )
        if (selected) {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(palette.button),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Check, contentDescription = null, tint = palette.buttonInk, modifier = Modifier.size(14.dp))
            }
        }
    }
}
