package ru.familybudget.app.ui

import ru.familybudget.core.money.editableAmount
import ru.familybudget.core.money.positiveAmountOrNull

import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material3.Checkbox
import androidx.compose.material3.OutlinedTextField
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ru.familybudget.app.BuildConfig
import ru.familybudget.app.data.BudgetRepository
import ru.familybudget.app.data.CloudSync
import ru.familybudget.app.data.Ledger
import ru.familybudget.app.data.MonthStore
import ru.familybudget.app.data.Session
import ru.familybudget.app.data.SettingsStore
import ru.familybudget.app.data.ThemeMode
import ru.familybudget.app.data.YandexDisk
import ru.familybudget.app.ui.theme.LocalPalette
import ru.familybudget.core.importing.CounterLink
import ru.familybudget.core.importing.DraftDisposition
import ru.familybudget.core.importing.DraftLine
import ru.familybudget.core.importing.ImportPipeline
import ru.familybudget.core.importing.OccurrenceRef
import ru.familybudget.core.importing.ParsedStatement
import ru.familybudget.core.importing.StatementParsers
import ru.familybudget.core.exporting.CsvExport
import ru.familybudget.core.exporting.ExportRow
import ru.familybudget.core.model.Account
import ru.familybudget.core.model.CapitalBucket
import ru.familybudget.core.model.CapitalGroup
import java.time.YearMonth
import ru.familybudget.core.model.Category
import ru.familybudget.core.model.CategoryKind
import ru.familybudget.core.model.Frequency
import ru.familybudget.core.model.OccurrenceStatus
import ru.familybudget.core.model.OperationStatus
import ru.familybudget.core.model.OperationType
import ru.familybudget.core.model.PlannedPayment
import ru.familybudget.core.money.Kopecks
import ru.familybudget.core.money.formatRub
import ru.familybudget.core.money.parseAmount
import ru.familybudget.core.text.Ru
import java.io.ByteArrayInputStream
import java.nio.charset.Charset
import java.time.LocalDate
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject

@HiltViewModel
class MoreViewModel @Inject constructor(
    session: Session,
    val months: MonthStore,
    private val repository: BudgetRepository,
    private val settings: SettingsStore,
    private val yandex: YandexDisk,
    private val sync: CloudSync,
) : ViewModel() {
    val ledger = session.ledger
    val theme = settings.theme
    val folder = settings.folder
    val fontScale = settings.fontScale
    fun setTheme(mode: ThemeMode) = viewModelScope.launch { settings.setTheme(mode) }
    fun setFontScale(value: Float) = viewModelScope.launch { settings.setFontScale(value) }
    fun exportCsv(month: YearMonth, onMessage: (String) -> Unit) = viewModelScope.launch {
        val l = ledger.value
        val from = month.atDay(1)
        val to = month.atEndOfMonth()
        val rows = l.operations.filter { !it.date.isBefore(from) && !it.date.isAfter(to) }.map { op ->
            val signed = if (op.type == OperationType.EXPENSE) -op.amountKopecks else op.amountKopecks
            ExportRow(
                op.date, op.type, signed, "RUB",
                l.categories.firstOrNull { it.id == op.categoryId }?.name.orEmpty(),
                l.accounts.firstOrNull { it.id == op.accountId }?.name.orEmpty(),
                "", "", op.comment, "проведена", "вручную",
            )
        }
        runCatching { yandex.upload("budget_$month.csv", CsvExport.render(rows).toByteArray()) }
            .onSuccess { onMessage("CSV загружен на Диск: $it") }
            .onFailure { onMessage(it.message ?: "Не удалось выгрузить CSV") }
    }
    fun renameBudget(name: String) = viewModelScope.launch { repository.renameHousehold(name) }
    fun renameMe(name: String) = viewModelScope.launch {
        val id = ledger.value.members.firstOrNull()?.id ?: return@launch
        repository.renameMember(id, name)
    }
    fun saveYandex(id: String, secret: String) = viewModelScope.launch { settings.setClient(id, secret) }
    fun setFolder(value: String) = viewModelScope.launch { settings.setFolder(value) }
    fun exchange(code: String, onDone: (String) -> Unit) = viewModelScope.launch {
        try {
            yandex.exchangeCode(code)
            onDone("Яндекс Диск подключён")
        } catch (error: Exception) {
            onDone(error.message ?: "Не удалось получить токен")
        }
    }
    suspend fun clientId() = settings.clientId()
    suspend fun hasToken() = settings.token() != null
    fun authUrl(id: String) = yandex.authorizeUrl(id)
    fun signOut() = sync.signOut()
    fun email() = sync.signedInEmail()
    fun invite(email: String) = sync.invite(email)
    fun saveAccount(account: ru.familybudget.core.model.Account) = viewModelScope.launch { repository.saveAccount(account) }
    fun archiveAccount(id: String) = viewModelScope.launch { repository.archiveAccount(id, true) }
    fun saveCategory(category: Category) = viewModelScope.launch { repository.saveCategory(category) }
    fun savePlanned(payment: PlannedPayment, done: () -> Unit) = viewModelScope.launch {
        if (repository.savePlanned(payment)) done()
    }
    fun deletePlanned(id: String) = viewModelScope.launch { repository.deletePlanned(id) }
    fun confirm(id: String, amount: Long?, done: (Boolean) -> Unit) = viewModelScope.launch {
        done(repository.confirmOccurrence(id, amount))
    }
    fun skip(id: String) = viewModelScope.launch { repository.skipOccurrence(id) }
    fun resolve(id: String, categoryId: String?, transferTo: String?, learn: Boolean) =
        viewModelScope.launch { repository.resolveReview(id, categoryId, transferTo, learn) }
    fun deleteOp(id: String) = viewModelScope.launch { repository.deleteOperation(id) }
    fun restoreOp(id: String) = viewModelScope.launch { repository.restoreOperation(id) }
    fun prepare(statements: List<ParsedStatement>, onPlan: (List<DraftLine>, List<CounterLink>, List<String>) -> Unit) {
        viewModelScope.launch {
            val ledger = ledger.value
            val plan = ImportPipeline.prepare(
                statements,
                repository.existingRefs(),
                ledger.excluded.map { it.key }.toSet(),
                ledger.rules,
                ledger.occurrences.filter { it.status == OccurrenceStatus.PENDING }.map {
                    val payment = ledger.planned.firstOrNull { p -> p.id == it.plannedPaymentId }
                    OccurrenceRef(it.id, it.due, payment?.amountKopecks ?: 0L, payment?.categoryId, "pending")
                },
            )
            onPlan(plan.lines, plan.links, plan.warnings)
        }
    }
    fun commit(lines: List<DraftLine>, links: List<CounterLink>, learn: Set<String>, onDone: () -> Unit) =
        viewModelScope.launch {
            repository.commitImport(lines, links, learn)
            lines.mapNotNull { line -> line.mask?.let { Triple(line.bank, it, line) } }
            onDone()
        }
    fun exclude(bank: String, mask: String, title: String, excluded: Boolean) =
        viewModelScope.launch { repository.setExclusion(bank, mask, title, excluded) }
}

@Composable
fun SettingsRoute(
    onBack: () -> Unit,
    onImport: () -> Unit,
    onPlanned: () -> Unit,
    onAccounts: () -> Unit,
    onCategories: () -> Unit,
    onReview: () -> Unit,
    onMessage: (String) -> Unit,
) {
    val vm: MoreViewModel = hiltViewModel()
    val ledger by vm.ledger.collectAsState()
    val scale by vm.fontScale.collectAsState(1f)
    val folder by vm.folder.collectAsState("/Finance")
    val palette = LocalPalette.current
    val context = LocalContext.current
    var budget by remember(ledger.householdName) { mutableStateOf(ledger.householdName) }
    var me by remember(ledger.members.firstOrNull()?.displayName) { mutableStateOf(ledger.members.firstOrNull()?.displayName ?: "") }
    var client by remember { mutableStateOf("") }
    var secret by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var invite by remember { mutableStateOf("") }
    var connected by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        client = vm.clientId()
        connected = vm.hasToken()
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val task = GoogleSignIn.getSignedInAccountFromIntent(result.data)
        try {
            val account = task.getResult(ApiException::class.java)
            val credential = GoogleAuthProvider.getCredential(account.idToken, null)
            FirebaseAuth.getInstance().signInWithCredential(credential).addOnSuccessListener {
                onMessage("Вход выполнен")
            }.addOnFailureListener { onMessage(it.message ?: "Не удалось войти") }
        } catch (error: Exception) {
            onMessage(error.message ?: "Вход отменён")
        }
    }
    Column(Modifier.fillMaxSize().background(palette.page).verticalScroll(rememberScrollState()).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Назад", tint = palette.ink, modifier = Modifier.clickable(onClick = onBack))
            Text("Настройки", color = palette.ink, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 12.dp))
        }

        // Блок 1: Размер шрифта (перенесён из «Параметров учёта»)
        Text("Размер шрифта", color = palette.muted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 18.dp, bottom = 6.dp))
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(palette.card).padding(14.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(0.9f to "Мелкий", 1f to "Обычный", 1.15f to "Крупный", 1.3f to "Очень").forEach { (value, label) ->
                    Text(
                        label,
                        color = if (scale == value) palette.buttonInk else palette.ink,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (scale == value) palette.button else palette.page)
                            .clickable { vm.setFontScale(value) }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        fontSize = 12.sp,
                    )
                }
            }
        }

        // Блок 2: Профиль
        Text("Профиль", color = palette.muted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 18.dp, bottom = 6.dp))
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(palette.card).padding(14.dp)) {
            Text(budget.ifBlank { "Семейный бюджет" }, color = palette.ink, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
            Text(if (ledger.members.size > 1) "Совместный бюджет" else "Личный бюджет", color = palette.muted, fontSize = 12.sp, modifier = Modifier.padding(bottom = 10.dp))
            OutlinedTextField(budget, { budget = it }, label = { Text("Название бюджета") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            TextButton(onClick = { vm.renameBudget(budget); onMessage("Название сохранено") }) { Text("Сохранить название") }
            OutlinedTextField(me, { me = it }, label = { Text("Ваше имя") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            TextButton(onClick = { vm.renameMe(me); onMessage("Имя сохранено") }) { Text("Сохранить имя") }
        }

        // Блок 3: Данные и экспорт (без дублей Категорий, Стиля, Счетов и Автоплатежей)
        Text("Данные и экспорт", color = palette.muted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 18.dp, bottom = 6.dp))
        SettingsLink("Экспорт CSV на Яндекс Диск", "За ${Ru.monthTitle(YearMonth.now())}") { vm.exportCsv(YearMonth.now(), onMessage) }
        SettingsLink("Импорт выписки", "Т-Банк и ВТБ") { onImport() }
        SettingsLink("Операции на разбор", "${ledger.operations.count { it.status == OperationStatus.REVIEW }} шт.") { onReview() }

        // Блок 4: Яндекс Диск
        Text("Яндекс Диск", color = palette.muted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 18.dp, bottom = 6.dp))
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(palette.card).padding(14.dp)) {
            OutlinedTextField(folder, { vm.setFolder(it) }, label = { Text("Папка, по умолчанию /Finance") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            OutlinedTextField(client, { client = it }, label = { Text("Client ID") }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp), singleLine = true)
            OutlinedTextField(secret, { secret = it }, label = { Text("Client secret, если есть") }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp), singleLine = true)
            TextButton(onClick = { vm.saveYandex(client, secret); onMessage("Ключи сохранены") }) { Text("Сохранить ключи") }
            TextButton(onClick = {
                vm.saveYandex(client, secret)
                if (client.isBlank()) onMessage("Сначала укажите Client ID")
                else context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(vm.authUrl(client))))
            }) { Text("Получить код в браузере") }
            OutlinedTextField(code, { code = it }, label = { Text("Код подтверждения") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            TextButton(onClick = { vm.exchange(code, onMessage); connected = true }) { Text(if (connected) "Токен есть, обновить" else "Подключить Диск") }
        }

        // Блок 5: Синхронизация
        Text("Синхронизация", color = palette.muted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 18.dp, bottom = 6.dp))
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(palette.card).padding(14.dp)) {
            if (!BuildConfig.FIREBASE_ENABLED) {
                Text("Локальный режим: приложение работает на этом телефоне. Чтобы включить Google и Firestore, добавьте google-services.json и пересоберите.", color = palette.muted, fontSize = 13.sp)
            } else {
                val email = vm.email()
                if (email == null) {
                    PrimaryButton("Войти через Google") {
                        val id = context.resources.getIdentifier("default_web_client_id", "string", context.packageName)
                        if (id == 0) {
                            onMessage("Не найден web client id")
                        } else {
                            val opts = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN).requestIdToken(context.getString(id)).requestEmail().build()
                            launcher.launch(GoogleSignIn.getClient(context, opts).signInIntent)
                        }
                    }
                } else {
                    Text("Аккаунт: $email", color = palette.ink)
                    OutlinedTextField(invite, { invite = it }, label = { Text("Email второго участника") }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp), singleLine = true)
                    TextButton(onClick = { vm.invite(invite); onMessage("Приглашение сохранено") }) { Text("Пригласить") }
                    TextButton(onClick = { vm.signOut(); onMessage("Вышли из аккаунта") }) { Text("Выйти") }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun ThemeRow(title: String, subtitle: String, icon: ImageVector, selected: Boolean, onClick: () -> Unit) {
    val palette = LocalPalette.current
    Row(
        Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(palette.card)
            .border(1.dp, if (selected) Color(0xFF6D5BD0) else Color.Transparent, RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = palette.ink)
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(title, color = palette.ink)
            Text(subtitle, color = palette.muted, fontSize = 12.sp)
        }
        if (selected) Icon(Icons.Outlined.Check, null, tint = Color(0xFF6D5BD0))
    }
}

@Composable
private fun SettingsLink(title: String, subtitle: String, onClick: () -> Unit) {
    val palette = LocalPalette.current
    Row(
        Modifier.fillMaxWidth().padding(bottom = 8.dp).clip(RoundedCornerShape(18.dp)).background(palette.card).clickable(onClick = onClick).padding(14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column {
            Text(title, color = palette.ink)
            Text(subtitle, color = palette.muted, fontSize = 12.sp)
        }
        Text("›", color = palette.muted, fontSize = 22.sp)
    }
}

@Composable
fun OperationsRoute(onBack: () -> Unit, onOpen: (String) -> Unit) {
    val vm: MoreViewModel = hiltViewModel()
    val ledger by vm.ledger.collectAsState()
    val palette = LocalPalette.current
    val snack = remember { androidx.compose.material3.SnackbarHostState() }
    val scope = rememberCoroutineScope()
    Box(Modifier.fillMaxSize()) {
        OperationsList(ledger, revealedId = null, onBack = onBack, onOpen = onOpen, onDelete = { id ->
            vm.deleteOp(id)
            scope.launch {
                val result = snack.showSnackbar("Операция удалена", actionLabel = "Отменить")
                if (result == androidx.compose.material3.SnackbarResult.ActionPerformed) vm.restoreOp(id)
            }
        })
        androidx.compose.material3.SnackbarHost(snack, Modifier.align(Alignment.BottomCenter).padding(12.dp))
    }
}

@Composable
fun OperationsPreview(revealed: Boolean = false) {
    val today = LocalDate.now()
    val ledger = previewLedger().let { source ->
        source.copy(operations = source.operations.mapIndexed { index, op ->
            val day = if (index < 2) today else today.minusDays(1)
            op.copy(date = day, recordedAt = day.atTime(20, 47 - index))
        })
    }
    OperationsList(ledger, revealedId = if (revealed) ledger.operations.firstOrNull()?.id else null, onBack = {}, onOpen = {}, onDelete = {})
}

@Composable
private fun OperationsList(
    ledger: Ledger,
    revealedId: String?,
    onBack: () -> Unit,
    onOpen: (String) -> Unit,
    onDelete: (String) -> Unit,
) {
    val palette = LocalPalette.current
    val today = LocalDate.now()
    val ops = ledger.operations.filter { it.status == OperationStatus.POSTED }.sortedByDescending { it.recordedAt }
    SimplePage("Операции", onBack) {
        if (ops.isEmpty()) {
            Text("Пока нет операций", color = palette.muted)
        }
        var lastDay: LocalDate? = null
        ops.forEach { op ->
            if (op.date != lastDay) {
                Text(
                    dayHeader(op.date, today),
                    color = palette.muted,
                    fontSize = 13.sp,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                    modifier = Modifier.padding(top = 12.dp, bottom = 4.dp),
                )
                lastDay = op.date
            }
            RevealOperation(op, ledger, revealedId == op.id, onOpen = { onOpen(op.id) }, onDelete = { onDelete(op.id) })
        }
    }
}

@Composable
private fun RevealOperation(
    op: ru.familybudget.core.model.Operation,
    ledger: Ledger,
    revealed: Boolean,
    onOpen: () -> Unit,
    onDelete: () -> Unit,
) {
    val palette = LocalPalette.current
    var open by remember(revealed) { mutableStateOf(revealed) }
    val shift by androidx.compose.animation.core.animateDpAsState(if (open) (-112).dp else 0.dp, label = "swipe")
    val category = ledger.categories.firstOrNull { it.id == op.categoryId }
    val account = ledger.accounts.firstOrNull { it.id == op.accountId }
    Box(Modifier.fillMaxWidth().height(68.dp)) {
        Row(Modifier.align(Alignment.CenterEnd), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Box(
                Modifier.size(48.dp).clip(RoundedCornerShape(14.dp)).background(palette.card).clickable { onOpen() },
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Outlined.Edit, "Редактировать", tint = palette.ink) }
            Box(
                Modifier.size(48.dp).clip(RoundedCornerShape(14.dp)).background(Color(0xFF8E2F45)).clickable(onClick = onDelete),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Outlined.Delete, "Удалить", tint = Color.White) }
        }
        Row(
            Modifier
                .fillMaxSize()
                .offset(x = shift)
                .background(palette.page)
                .pointerInput(Unit) {
                    detectHorizontalDragGestures { _, drag ->
                        if (drag < -16f) open = true
                        if (drag > 16f) open = false
                    }
                }
                .clickable { if (open) open = false else onOpen() },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CategoryIconBadge(
                iconKey = category?.iconKey ?: if (op.type == OperationType.TRANSFER) "swap" else "star",
                colorIdx = category?.colorIdx ?: 0,
                size = 40.dp,
            )
            Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                Text(category?.name ?: "Операция", color = palette.ink, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold, maxLines = 1)
                Text(account?.name ?: "", color = palette.muted, fontSize = 12.sp, maxLines = 1)
            }
            Column(horizontalAlignment = Alignment.End) {
                val sign = if (op.type == OperationType.INCOME) "+" else "−"
                Text(
                    "$sign${Kopecks(op.amountKopecks).formatRub()}",
                    color = if (op.type == OperationType.INCOME) palette.positive else palette.ink,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                )
                Text(
                    "%02d:%02d".format(op.recordedAt.hour, op.recordedAt.minute),
                    color = palette.muted,
                    fontSize = 12.sp,
                )
            }
        }
    }
}

private fun dayHeader(date: LocalDate, today: LocalDate): String = when (date) {
    today -> "Сегодня"
    today.minusDays(1) -> "Вчера"
    else -> "${date.dayOfMonth} ${Ru.MONTHS_GEN[date.monthValue - 1]}"
}

@Composable
fun PlannedRoute(onBack: () -> Unit, onEdit: (String?) -> Unit) {
    val vm: MoreViewModel = hiltViewModel()
    val ledger by vm.ledger.collectAsState()
    SimplePage("Плановые платежи", onBack) {
        ledger.planned.forEach { payment ->
            val category = ledger.categories.firstOrNull { it.id == payment.categoryId }
            val next = ledger.occurrences.filter { it.plannedPaymentId == payment.id && it.status == OccurrenceStatus.PENDING }.minByOrNull { it.due }
            SettingsLink(
                category?.name ?: "Платёж",
                "${Kopecks(payment.amountKopecks).formatRub()} · ${freqName(payment.frequency)}" + (next?.let { " · ${Ru.dayMonth(it.due)}" } ?: ""),
            ) { onEdit(payment.id) }
        }
        PrimaryButton("Новый платёж") { onEdit(null) }
    }
}

@Composable
fun PlannedEditRoute(id: String?, onBack: () -> Unit) {
    val vm: MoreViewModel = hiltViewModel()
    val ledger by vm.ledger.collectAsState()
    val existing = ledger.planned.firstOrNull { it.id == id }
    var amount by remember(existing?.id) { mutableStateOf(existing?.let { editableAmount(it.amountKopecks) } ?: "") }
    var category by remember(existing?.id) { mutableStateOf(existing?.categoryId ?: ledger.categories.firstOrNull { !it.archived }?.id) }
    var account by remember(existing?.id) { mutableStateOf(existing?.accountId ?: ledger.accounts.firstOrNull { !it.archived }?.id) }
    var frequency by remember(existing?.id) { mutableStateOf(existing?.frequency ?: Frequency.MONTHLY) }
    var start by remember(existing?.id) { mutableStateOf(existing?.start?.toString() ?: Ru.earliestDay().toString()) }
    var end by remember(existing?.id) { mutableStateOf(existing?.end?.toString().orEmpty()) }
    var comment by remember(existing?.id) { mutableStateOf(existing?.comment.orEmpty()) }
    var auto by remember(existing?.id) { mutableStateOf(existing?.autoPost ?: false) }
    val palette = LocalPalette.current
    SimplePage(if (id == null) "Новый платёж" else "Платёж", onBack) {
        OutlinedTextField(amount, { amount = it }, label = { Text("Сумма, ₽") }, modifier = Modifier.fillMaxWidth())
        Text("Категория", color = palette.muted, modifier = Modifier.padding(top = 8.dp))
        ledger.categories.filter { !it.archived }.forEach { item ->
            Text(item.name, color = if (item.id == category) palette.buttonInk else palette.ink, modifier = Modifier.padding(top = 4.dp).clip(RoundedCornerShape(12.dp)).background(if (item.id == category) palette.button else palette.card).clickable { category = item.id }.padding(8.dp))
        }
        Text("Счёт", color = palette.muted, modifier = Modifier.padding(top = 8.dp))
        ledger.accounts.filter { !it.archived }.forEach { item ->
            Text(item.name, color = if (item.id == account) palette.buttonInk else palette.ink, modifier = Modifier.padding(top = 4.dp).clip(RoundedCornerShape(12.dp)).background(if (item.id == account) palette.button else palette.card).clickable { account = item.id }.padding(8.dp))
        }
        Text("Частота", color = palette.muted, modifier = Modifier.padding(top = 8.dp))
        Frequency.entries.forEach { item ->
            Text(freqName(item), color = if (item == frequency) palette.buttonInk else palette.ink, modifier = Modifier.padding(top = 4.dp).clip(RoundedCornerShape(12.dp)).background(if (item == frequency) palette.button else palette.card).clickable { frequency = item }.padding(8.dp))
        }
        OutlinedTextField(start, { start = it }, label = { Text("Начало, ГГГГ-ММ-ДД") }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
        OutlinedTextField(end, { end = it }, label = { Text("Конец, необязательно") }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
        OutlinedTextField(comment, { comment = it }, label = { Text("Комментарий") }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
            Text("Проводить автоматически", modifier = Modifier.weight(1f), color = palette.ink)
            Switch(auto, { auto = it })
        }
        Text("По умолчанию в день платежа приходит уведомление, сумму можно поправить. Автопроведение включается отдельно.", color = palette.muted, fontSize = 12.sp, modifier = Modifier.padding(vertical = 8.dp))
        PrimaryButton("Сохранить") {
            val cat = category ?: return@PrimaryButton
            val acc = account ?: return@PrimaryButton
            val parsedStart = runCatching { LocalDate.parse(start) }.getOrNull() ?: return@PrimaryButton
            val parsedEnd = end.takeIf { it.isNotBlank() }?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            vm.savePlanned(
                PlannedPayment(id ?: "", cat, positiveAmountOrNull(amount) ?: return@PrimaryButton,
                    frequency, acc, parsedStart, parsedEnd, comment, auto, true, existing?.memberId),
                onBack,
            )
        }
        if (id != null) TextButton(onClick = { vm.deletePlanned(id); onBack() }) { Text("Удалить") }
    }
}

@Composable
fun ConfirmRoute(id: String, onBack: () -> Unit) {
    val vm: MoreViewModel = hiltViewModel()
    val ledger by vm.ledger.collectAsState()
    val occ = ledger.occurrences.firstOrNull { it.id == id }
    val payment = ledger.planned.firstOrNull { it.id == occ?.plannedPaymentId }
    var amount by remember(payment?.id) { mutableStateOf(editableAmount(payment?.amountKopecks ?: 0L)) }
    var error by remember(id) { mutableStateOf("") }
    SimplePage("Подтвердить платёж", onBack) {
        if (error.isNotBlank()) Text(error, color = LocalPalette.current.negative)
        if (payment == null) {
            Text("Платёж уже проведён или удалён", color = LocalPalette.current.muted)
        } else {
            Text(ledger.categories.firstOrNull { it.id == payment.categoryId }?.name ?: "", color = LocalPalette.current.ink, fontSize = 20.sp)
            OutlinedTextField(amount, { amount = it }, label = { Text("Сумма, ₽") }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
            PrimaryButton("Подтвердить") {
                val value = positiveAmountOrNull(amount)
                if (value == null) error = "Введите сумму больше нуля с точностью до копеек"
                else vm.confirm(id, value) { ok ->
                    if (ok) onBack() else error = "Проведение недоступно. Проверьте статью, счёт и статус платежа."
                }
            }
            TextButton(onClick = { vm.skip(id); onBack() }) { Text("Пропустить") }
        }
    }
}

@Composable
fun ReviewRoute(onBack: () -> Unit) {
    val vm: MoreViewModel = hiltViewModel()
    val ledger by vm.ledger.collectAsState()
    val items = ledger.operations.filter { it.status == OperationStatus.REVIEW }
    var current by remember { mutableStateOf<String?>(null) }
    SimplePage("На разбор", onBack) {
        if (items.isEmpty()) Text("Очередь пуста", color = LocalPalette.current.muted)
        items.forEach { op ->
            SettingsLink(op.comment.ifBlank { "Операция" }, "${Ru.dayMonth(op.date)} · ${Kopecks(op.amountKopecks).formatRub()}") { current = op.id }
        }
    }
    val id = current
    if (id != null) {
        ReviewDialog(id, ledger, onClose = { current = null }, onSave = { category, learnFlag ->
            vm.resolve(id, category, null, learnFlag)
            current = null
        }, onDelete = { vm.deleteOp(id); current = null })
    }
}

@Composable
private fun ReviewDialog(
    id: String,
    ledger: Ledger,
    onClose: () -> Unit,
    onSave: (String?, Boolean) -> Unit,
    onDelete: () -> Unit,
) {
    var category by remember(id) { mutableStateOf(ledger.categories.firstOrNull { it.kind == CategoryKind.EXPENSE }?.id) }
    var learn by remember(id) { mutableStateOf(true) }
    AlertDialog(
            onDismissRequest = onClose,
            title = { Text(ledger.operations.firstOrNull { it.id == id }?.comment ?: "Операция") },
            text = {
                Column {
                    ledger.categories.filter { it.kind == CategoryKind.EXPENSE && !it.archived }.forEach { item ->
                        Text(item.name, modifier = Modifier.clickable { category = item.id }.padding(vertical = 4.dp), color = if (category == item.id) LocalPalette.current.incomeFg else LocalPalette.current.ink)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Запомнить", modifier = Modifier.weight(1f))
                        Switch(learn, { learn = it })
                    }
                }
            },
            confirmButton = { TextButton(onClick = { onSave(category, learn) }) { Text("Провести") } },
            dismissButton = { TextButton(onClick = onDelete) { Text("Удалить") } },
        )
}

@Composable
fun AccountsRoute(onBack: () -> Unit) {
    val vm: MoreViewModel = hiltViewModel()
    val ledger by vm.ledger.collectAsState()
    AccountsListBody(
        ledger = ledger,
        onBack = onBack,
        onSave = { vm.saveAccount(it) },
        onArchive = { vm.archiveAccount(it) },
    )
}

@Composable
fun AccountsListBody(
    ledger: Ledger,
    onBack: () -> Unit,
    onSave: (ru.familybudget.core.model.Account) -> Unit,
    onArchive: (String) -> Unit,
) {
    val palette = LocalPalette.current
    var edit by remember { mutableStateOf<ru.familybudget.core.model.Account?>(null) }
    var creating by remember { mutableStateOf(false) }
    val active = ledger.accounts.filter { !it.archived }
    SimplePage("Счета", onBack) {
        AccountSection(
            title = "Резервный фонд",
            accounts = active.filter { it.capitalBucket == CapitalBucket.RESERVE },
        ) { edit = it }
        AccountSection(
            title = "Денежные средства",
            accounts = active.filter { it.capitalBucket == CapitalBucket.CASH },
        ) { edit = it }
        AccountSection(
            title = "Недвижимость",
            accounts = active.filter { it.capitalBucket == CapitalBucket.PROPERTY },
        ) { edit = it }
        Spacer(Modifier.height(16.dp))
        AccountSection("Движимое имущество", active.filter { it.capitalBucket == CapitalBucket.MOVABLE }) { edit = it }
        PrimaryButton("Добавить счёт") { creating = true }
        Spacer(Modifier.height(96.dp))
    }
    val target = if (creating) ru.familybudget.core.model.Account("", "", CapitalGroup.ACCOUNTS, null, null, "RUB", 0, Ru.earliestDay(), null, false) else edit
    if (target != null) {
        MoreAccountDialog(
            source = target,
            onDismiss = { edit = null; creating = false },
            onSave = {
                onSave(it)
                edit = null
                creating = false
            },
            onArchive = if (target.id.isNotBlank()) ({
                onArchive(target.id)
                edit = null
                creating = false
            }) else null,
        )
    }
}

@Composable
fun AccountsListPreview() {
    AccountsListBody(
        ledger = previewLedger(),
        onBack = {},
        onSave = {},
        onArchive = {},
    )
}

@Composable
private fun AccountSection(
    title: String,
    accounts: List<ru.familybudget.core.model.Account>,
    onClick: (ru.familybudget.core.model.Account) -> Unit,
) {
    val palette = LocalPalette.current
    Text(
        title,
        color = palette.muted,
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(top = 18.dp, bottom = 6.dp),
    )
    if (accounts.isEmpty()) {
        Text("Нет счетов в этом разделе", color = palette.muted, fontSize = 13.sp)
        return
    }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(palette.card)) {
        accounts.forEach { account ->
            Row(
                Modifier.fillMaxWidth().clickable { onClick(account) }.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CategoryIconBadge(iconKey = account.iconKey, colorIdx = account.colorIdx, size = 34.dp)
                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Text(account.name, color = palette.ink, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    Text(accountSubtitle(account), color = palette.muted, fontSize = 12.sp, maxLines = 1)
                }
                Text("›", color = palette.muted, fontSize = 20.sp)
            }
        }
    }
}

private fun accountSubtitle(account: ru.familybudget.core.model.Account): String {
    val bank = account.bank?.trim().orEmpty()
    val mask = account.mask?.trim().orEmpty()
    if (bank.isNotBlank() || mask.isNotBlank()) {
        return listOfNotNull(
            bank.takeIf { it.isNotBlank() },
            mask.takeIf { it.isNotBlank() }?.let { "*$it" },
        ).joinToString(" · ")
    }
    return if (account.showOnExpenses) "на экране Расходы" else "актив"
}

@Composable
private fun MoreAccountDialog(
    source: ru.familybudget.core.model.Account,
    onDismiss: () -> Unit,
    onSave: (ru.familybudget.core.model.Account) -> Unit,
    onArchive: (() -> Unit)? = null,
) {
    val palette = LocalPalette.current
    var name by remember { mutableStateOf(source.name) }
    var bank by remember { mutableStateOf(source.bank.orEmpty()) }
    var opening by remember { mutableStateOf(ru.familybudget.core.money.editableAmount(source.openingBalanceKopecks)) }
    var archived by remember { mutableStateOf(source.archived) }
    var bucket by remember { mutableStateOf(source.capitalBucket) }
    var iconKey by remember { mutableStateOf(source.iconKey) }
    var colorIdx by remember { mutableStateOf(source.colorIdx) }
    var pickIcon by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    FullScreenEditDialog(
        title = if (source.id.isBlank()) "Новый счёт / актив" else "Счёт / актив",
        canSave = name.isNotBlank() && exactAmount(opening) != null,
        onDismiss = onDismiss,
        onSave = {
            val kopecks = exactAmount(opening) ?: source.openingBalanceKopecks
            val group = when (bucket) {
                CapitalBucket.MOVABLE, CapitalBucket.PROPERTY -> CapitalGroup.PROPERTY
                CapitalBucket.RESERVE -> if (source.group == CapitalGroup.INVESTMENTS) CapitalGroup.INVESTMENTS else CapitalGroup.RESERVE
                CapitalBucket.CASH -> if (source.group == CapitalGroup.CASH) CapitalGroup.CASH else CapitalGroup.ACCOUNTS
            }
            onSave(source.copy(name = name.trim().ifBlank { "Счёт" }, group = group, bank = bank.ifBlank { null }, openingBalanceKopecks = kopecks, archived = archived, iconKey = iconKey, colorIdx = colorIdx, isReserve = bucket != CapitalBucket.CASH, capitalBucket = bucket))
        },
        onDelete = if (source.id.isNotBlank() && onArchive != null) {
            { confirmDelete = true }
        } else {
            null
        },
    ) {
        OutlinedTextField(name, { name = it }, label = { Text("Название") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(10.dp))
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(palette.card).clickable { pickIcon = true }.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CategoryIconBadge(iconKey, colorIdx, size = 34.dp)
            Text("Иконка и цвет", color = palette.ink, modifier = Modifier.padding(start = 10.dp))
        }
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(bank, { bank = it }, label = { Text("Банк") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(opening, { opening = it }, label = { Text("Начальный остаток, ₽") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        CapitalBucketSelector(selected = bucket, onSelect = { bucket = it })
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
            Checkbox(archived, { archived = it })
            Text("В архиве", color = palette.ink)
        }
    }
    if (confirmDelete && onArchive != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Удалить «${source.name}»?") },
            text = { Text("Счёт будет скрыт в архив, а прежние операции и история сохранятся.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    onArchive()
                }) { Text("Удалить") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("Отмена") }
            },
        )
    }
    if (pickIcon) {
        IconAndColorPickerDialog(iconKey, colorIdx, { pickIcon = false }) { k, c ->
            iconKey = k
            colorIdx = c
            pickIcon = false
        }
    }
}

@Composable
fun CategoriesRoute(onBack: () -> Unit) {
    val vm: MoreViewModel = hiltViewModel()
    val ledger by vm.ledger.collectAsState()
    var edit by remember { mutableStateOf<Category?>(null) }
    SimplePage("Категории", onBack) {
        ledger.categories.forEach { category ->
            SettingsLink(category.name, if (category.archived) "скрыта" else category.groupName) { edit = category }
        }
        PrimaryButton("Новая категория") {
            edit = Category("", "", CategoryKind.EXPENSE, "Прочее", "other", 0xFF4E4944, 0xFFECE7E0, false, 300)
        }
    }
    if (edit != null) {
        CategoryDialog(edit!!, onDismiss = { edit = null }) { vm.saveCategory(it); edit = null }
    }
}

@Composable
private fun CategoryDialog(current: Category, onDismiss: () -> Unit, onSave: (Category) -> Unit) {
    var name by remember(current.id) { mutableStateOf(current.name) }
    var archived by remember(current.id) { mutableStateOf(current.archived) }
    AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("Категория") },
            text = {
                Column {
                    OutlinedTextField(name, { name = it }, label = { Text("Название") })
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Скрыть", modifier = Modifier.weight(1f))
                        Switch(archived, { archived = it })
                    }
                }
            },
            confirmButton = { TextButton(onClick = { onSave(current.copy(name = name, archived = archived)) }) { Text("Сохранить") } },
            dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } },
        )
}

@Composable
fun ImportRoute(onBack: () -> Unit, onMessage: (String) -> Unit) {
    val vm: MoreViewModel = hiltViewModel()
    val context = LocalContext.current
    val palette = LocalPalette.current
    var lines by remember { mutableStateOf<List<DraftLine>>(emptyList()) }
    var links by remember { mutableStateOf<List<CounterLink>>(emptyList()) }
    var warnings by remember { mutableStateOf<List<String>>(emptyList()) }
    var learn by remember { mutableStateOf(setOf<String>()) }
    var busy by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        busy = true
        kotlinx.coroutines.CoroutineScope(Dispatchers.IO).launch {
            val parsed = uris.map { uri -> readStatement(context, uri) }
            withContext(Dispatchers.Main) {
                vm.prepare(parsed) { ready, readyLinks, notes ->
                    lines = ready
                    links = readyLinks
                    warnings = notes
                    busy = false
                }
            }
        }
    }
    SimplePage("Импорт выписки", onBack) {
        Text("Можно выбрать несколько файлов сразу: CSV операций Т-Банка, справку Т-Банка PDF и выписку ВТБ. Счета, которые не нужно учитывать, выключаются и запоминаются.", color = palette.muted, fontSize = 13.sp)
        PrimaryButton(if (busy) "Читаем файлы…" else "Выбрать файлы") {
            picker.launch(arrayOf("text/*", "application/pdf", "application/*", "*/*"))
        }
        warnings.forEach { Text(it, color = palette.muted, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp)) }
        val accounts = lines.mapNotNull { line -> line.mask?.let { mask -> line.bank to mask } }.distinct()
        accounts.forEach { (bank, mask) ->
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(ImportPipelineTitle(bank, mask), modifier = Modifier.weight(1f), color = palette.ink)
                Text(
                    "Не импортировать",
                    color = palette.expenseFg,
                    modifier = Modifier.clickable {
                        vm.exclude(bank, mask, ImportPipelineTitle(bank, mask), true)
                        lines = lines.filterNot { it.bank == bank && it.mask == mask }
                    },
                )
            }
        }
        lines.filter { it.disposition != DraftDisposition.DUPLICATE }.forEach { line ->
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(line.description.ifBlank { line.disposition.name }, color = palette.ink, fontSize = 14.sp)
                    Text("${Ru.dayMonth(line.date)} · ${line.suggestionReason ?: ""}", color = palette.muted, fontSize = 12.sp)
                }
                Text(Kopecks(if (line.type == ru.familybudget.core.model.OperationType.EXPENSE) -line.amountKopecks else line.amountKopecks).formatRub(), color = palette.ink)
            }
        }
        if (lines.any { it.disposition == DraftDisposition.POST || it.disposition == DraftDisposition.TRANSFER || it.disposition == DraftDisposition.REVIEW }) {
            PrimaryButton("Провести") {
                vm.commit(
                    lines.filter { it.disposition == DraftDisposition.POST || it.disposition == DraftDisposition.TRANSFER || it.disposition == DraftDisposition.REVIEW },
                    links,
                    learn,
                ) {
                    onMessage("Импорт записан")
                    onBack()
                }
            }
        }
    }
}

private fun ImportPipelineTitle(bank: String, mask: String) = when (bank) {
    "tbank" -> "Т-Банк *$mask"
    "vtb" -> "ВТБ *$mask"
    else -> "Счёт *$mask"
}

private val pdfReady = AtomicBoolean(false)

private fun readStatement(context: android.content.Context, uri: Uri): ParsedStatement {
    val name = context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
        val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
        if (cursor.moveToFirst() && index >= 0) cursor.getString(index) else null
    } ?: "statement"
    val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: ByteArray(0)
    return try {
        val text = if (name.endsWith(".pdf", true) || bytes.take(4).toByteArray().decodeToString() == "%PDF") {
            if (pdfReady.compareAndSet(false, true)) PDFBoxResourceLoader.init(context.applicationContext)
            PDDocument.load(ByteArrayInputStream(bytes)).use { PDFTextStripper().getText(it) }
        } else decodeText(bytes)
        StatementParsers.parse(name, text)
    } catch (error: Exception) {
        ParsedStatement(name, "unknown", emptyList(), listOf("$name: ${error.message ?: "не прочитан"}"))
    }
}

private fun decodeText(bytes: ByteArray): String {
    val utf = bytes.toString(Charsets.UTF_8)
    if ('\uFFFD' in utf) return bytes.toString(Charset.forName("windows-1251"))
    if (!utf.contains("Дата") && !utf.contains("Описание")) {
        val cp = bytes.toString(Charset.forName("windows-1251"))
        if (cp.contains("Дата") || cp.contains("Описание")) return cp
    }
    return utf
}

@Composable
private fun SimplePage(title: String, onBack: () -> Unit, content: @Composable () -> Unit) {
    val palette = LocalPalette.current
    Column(Modifier.fillMaxSize().background(palette.page).verticalScroll(rememberScrollState()).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 12.dp)) {
            Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Назад", tint = palette.ink, modifier = Modifier.clickable(onClick = onBack))
            Text(title, color = palette.ink, fontSize = 22.sp, modifier = Modifier.padding(start = 12.dp))
        }
        content()
        Spacer(Modifier.height(80.dp))
    }
}

private fun freqName(frequency: Frequency) = when (frequency) {
    Frequency.WEEKLY -> "каждую неделю"
    Frequency.MONTHLY -> "каждый месяц"
    Frequency.QUARTERLY -> "раз в квартал"
    Frequency.YEARLY -> "раз в год"
}

private fun groupLabel(group: CapitalGroup) = when (group) {
    CapitalGroup.RESERVE -> "Резерв"
    CapitalGroup.INVESTMENTS -> "Инвестиции"
    CapitalGroup.ACCOUNTS -> "Счета и карты"
    CapitalGroup.CASH -> "Наличные и валюта"
    CapitalGroup.PROPERTY -> "Недвижимость"
}
