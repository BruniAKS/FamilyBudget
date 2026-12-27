package ru.familybudget.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.semantics.Role
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material.icons.outlined.ShowChart
import androidx.compose.material.icons.outlined.TrackChanges
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import kotlinx.coroutines.launch
import ru.familybudget.app.ui.theme.LocalPalette

// Ignore repeated callbacks during the exit animation. Never remove the home destination.
private fun NavHostController.closeChild(): Boolean {
    if (previousBackStackEntry == null) return false
    return popBackStack()
}

object Routes {
    const val HOME = "home"
    const val LIMITS = "limits"
    const val CAPITAL = "capital"
    const val REPORTS = "reports"
    const val SETTINGS = "settings"
    const val ENTRY = "entry?opId={opId}"
    const val OPS = "ops"
    const val PLANNED = "planned"
    const val PLANNED_EDIT = "planned/edit?id={id}"
    const val CONFIRM = "confirm/{id}"
    const val IMPORT = "import"
    const val REVIEW = "review"
    const val ACCOUNTS = "accounts"
    const val CATEGORIES = "categories?kind={kind}"
    const val REPORTS_HUB = "reports?kind={kind}"
    const val APP_SETTINGS = "app_settings"
    const val BACKUPS = "backups"
    const val AUTOPAY = "autopay"
    const val AUTOPAY_EDIT = "autopay/edit?id={id}"
    const val CHARTS = "charts?mode={mode}"
    const val CREDIT_EDIT = "credit/edit?id={id}&amount={amount}&target={target}"
    const val STYLE = "style"
    const val EDIT_OP = "edit_op/{opId}"
}

internal val LocalEditedOperation = androidx.compose.runtime.compositionLocalOf {
    androidx.compose.runtime.mutableStateOf<String?>(null)
}

@Composable
fun BudgetRoot(openOccurrence: String?) {
    val edited = remember { androidx.compose.runtime.mutableStateOf<String?>(null) }
    LaunchedEffect(edited.value) {
        if (edited.value != null) {
            kotlinx.coroutines.delay(3200)
            edited.value = null
        }
    }
    androidx.compose.runtime.CompositionLocalProvider(LocalEditedOperation provides edited) {
        BudgetNavigation(openOccurrence)
    }
}

@Composable
private fun BudgetNavigation(openOccurrence: String?) {
    val nav = rememberNavController()
    val snack = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val message: (String) -> Unit = { text -> scope.launch { snack.showSnackbar(text) } }
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val showNav = route == Routes.HOME
    LaunchedEffect(openOccurrence) {
        if (!openOccurrence.isNullOrBlank()) nav.navigate("confirm/$openOccurrence")
    }
    val palette = LocalPalette.current
    Scaffold(
        containerColor = palette.page,
        snackbarHost = { SnackbarHost(snack) },
        bottomBar = {
            if (showNav) {
                BudgetBar(tab) { index -> tab = index }
            }
        },
    ) { padding ->
        NavHost(nav, Routes.HOME, Modifier.padding(padding)) {
            composable(Routes.HOME) {
                MainPager(
                    page = tab,
                    onPage = { tab = it },
                    onAll = { nav.navigate(Routes.OPS) },
                    onReview = { nav.navigate(Routes.REVIEW) },
                    onEditPlanned = { nav.navigate("confirm/$it") },
                    onPlanned = { nav.navigate(Routes.PLANNED) },
                    onOpen = { nav.navigate("edit_op/$it") },
                    onSettings = { nav.navigate(Routes.SETTINGS) },
                    onAccounts = { nav.navigate(Routes.ACCOUNTS) },
                    onImport = { nav.navigate(Routes.IMPORT) },
                    onMessage = message,
                    onReports = { nav.navigate("reports?kind=$it") },
                    onBorrow = { amount, account -> nav.navigate("credit/edit?id=&amount=$amount&target=" + android.net.Uri.encode(account)) },
                    onCredit = { nav.navigate("credit/edit?id=${it ?: ""}") },
                    onAppSettings = { nav.navigate(Routes.APP_SETTINGS) },
                    onBackups = { nav.navigate(Routes.BACKUPS) },
                    onAutopay = { nav.navigate(Routes.AUTOPAY) },
                    onCharts = { nav.navigate("charts?mode=0") },
                    onCategories = { nav.navigate("categories?kind=EXPENSE") },
                    onStyle = { nav.navigate(Routes.STYLE) },
                )
            }
            composable(Routes.SETTINGS) {
                AccountingParamsRoute(
                    onBack = { nav.closeChild() },
                    onAccounts = { nav.navigate(Routes.ACCOUNTS) },
                    onExpenseCategories = { nav.navigate("categories?kind=EXPENSE") },
                    onIncomeCategories = { nav.navigate("categories?kind=INCOME") },
                    onAutopay = { nav.navigate(Routes.AUTOPAY) },
                    onImportBank = { nav.navigate(Routes.IMPORT) },
                    onCharts = { mode -> nav.navigate("charts?mode=$mode") },
                )
            }
            composable(
                Routes.ENTRY,
                arguments = listOf(navArgument("opId") { type = NavType.StringType; nullable = true; defaultValue = null }),
            ) { entry ->
                val id = entry.arguments?.getString("opId")?.takeIf { it.isNotBlank() }
                EntryRoute(
                    id,
                    onClose = { if (nav.currentBackStackEntry === entry) nav.closeChild() },
                    onHistory = { nav.navigate(Routes.OPS) },
                    onOpen = { nav.navigate("entry?opId=$it") },
                )
            }
            composable(Routes.OPS) { OperationsRoute({ nav.closeChild() }) { nav.navigate("edit_op/$it") } }
            composable(Routes.PLANNED) { PlannedRoute({ nav.closeChild() }) { nav.navigate("planned/edit?id=${it ?: ""}") } }
            composable(
                Routes.PLANNED_EDIT,
                arguments = listOf(navArgument("id") { type = NavType.StringType; nullable = true; defaultValue = null }),
            ) { entry ->
                val id = entry.arguments?.getString("id")?.takeIf { it.isNotBlank() }
                PlannedEditRoute(id) { nav.closeChild() }
            }
            composable(Routes.CONFIRM, arguments = listOf(navArgument("id") { type = NavType.StringType })) { entry ->
                ConfirmRoute(entry.arguments?.getString("id").orEmpty()) { nav.closeChild() }
            }
            composable(Routes.IMPORT) { ImportRoute({ nav.closeChild() }, message) }
            composable(Routes.REVIEW) { ReviewRoute { nav.closeChild() } }
            composable(Routes.ACCOUNTS) { AccountsRoute { nav.closeChild() } }
            composable(
                Routes.CATEGORIES,
                arguments = listOf(navArgument("kind") { type = NavType.StringType; defaultValue = "EXPENSE" }),
            ) { entry ->
                val kind = runCatching { ru.familybudget.core.model.CategoryKind.valueOf(entry.arguments?.getString("kind").orEmpty()) }
                    .getOrDefault(ru.familybudget.core.model.CategoryKind.EXPENSE)
                CategoriesManagerRoute(kind) { if (nav.currentBackStackEntry === entry) nav.closeChild() }
            }
            composable(
                Routes.REPORTS_HUB,
                arguments = listOf(navArgument("kind") { type = NavType.StringType; defaultValue = "EXPENSE" }),
            ) { entry ->
                val kind = runCatching { ru.familybudget.core.model.OperationType.valueOf(entry.arguments?.getString("kind").orEmpty()) }
                    .getOrDefault(ru.familybudget.core.model.OperationType.EXPENSE)
                ReportsHubRoute(kind) { nav.closeChild() }
            }
            composable(Routes.APP_SETTINGS) { NewSettingsRoute { nav.closeChild() } }
            composable(Routes.STYLE) { AppearancePage { nav.closeChild() } }
            composable(
                Routes.EDIT_OP,
                arguments = listOf(navArgument("opId") { type = NavType.StringType }),
            ) { entry ->
                EditOperationRoute(
                    opId = entry.arguments?.getString("opId").orEmpty(),
                    onClose = { if (nav.currentBackStackEntry === entry) nav.closeChild() },
                    onMessage = message,
                )
            }
            composable(Routes.BACKUPS) { BackupsRoute({ nav.closeChild() }, message) }
            composable(Routes.AUTOPAY) { AutopayRoute({ nav.closeChild() }, { nav.navigate("autopay/edit?id=${it ?: ""}") }, { nav.navigate("confirm/$it") }) }
            composable(
                Routes.AUTOPAY_EDIT,
                arguments = listOf(navArgument("id") { type = NavType.StringType; nullable = true; defaultValue = null }),
            ) { entry ->
                AutopayEditRoute(entry.arguments?.getString("id")?.takeIf { it.isNotBlank() }) { if (nav.currentBackStackEntry === entry) nav.closeChild() }
            }
            composable(
                Routes.CHARTS,
                arguments = listOf(navArgument("mode") { type = NavType.IntType; defaultValue = 0 }),
            ) { entry ->
                ChartsRoute(entry.arguments?.getInt("mode") ?: 0) { nav.closeChild() }
            }
            composable(
                Routes.CREDIT_EDIT,
                arguments = listOf(navArgument("amount") { type = NavType.LongType; defaultValue = 0L }, navArgument("target") { type = NavType.StringType; nullable = true; defaultValue = null }, navArgument("id") { type = NavType.StringType; nullable = true; defaultValue = null }),
            ) { entry ->
                CreditEditRoute(entry.arguments?.getString("id")?.takeIf { it.isNotBlank() }, entry.arguments?.getLong("amount") ?: 0L, entry.arguments?.getString("target")) { nav.closeChild() }
            }
        }
    }
}

@Composable
private fun MainPager(
    page: Int,
    onPage: (Int) -> Unit,
    onAll: () -> Unit,
    onReview: () -> Unit,
    onEditPlanned: (String) -> Unit,
    onPlanned: () -> Unit,
    onOpen: (String) -> Unit,
    onSettings: () -> Unit,
    onAccounts: () -> Unit,
    onImport: () -> Unit,
    onMessage: (String) -> Unit,
    onReports: (ru.familybudget.core.model.OperationType) -> Unit,
    onCredit: (String?) -> Unit,
    onBorrow: (Long, String) -> Unit,
    onAppSettings: () -> Unit,
    onBackups: () -> Unit,
    onAutopay: () -> Unit,
    onCharts: () -> Unit,
    onCategories: () -> Unit,
    onStyle: () -> Unit = {},
) {
    val pager = rememberPagerState(initialPage = page) { 5 }
    LaunchedEffect(page) {
        if (pager.currentPage != page) pager.animateScrollToPage(page)
    }
    LaunchedEffect(pager) {
        snapshotFlow { pager.settledPage }.collect { onPage(it) }
    }
    HorizontalPager(state = pager, modifier = Modifier.fillMaxSize(), beyondViewportPageCount = 4) { index ->
        when (index) {
            0 -> MoneyTabRoute(ru.familybudget.core.model.OperationType.EXPENSE, { onReports(ru.familybudget.core.model.OperationType.EXPENSE) }, onOpen, onMessage)
            1 -> MoneyTabRoute(ru.familybudget.core.model.OperationType.INCOME, { onReports(ru.familybudget.core.model.OperationType.INCOME) }, onOpen, onMessage, onBorrow)
            2 -> AccountsTabRoute(onMessage, onCredit)
            3 -> CapitalRoute(onAccounts = { onPage(2) }, onCredit = onCredit)
            else -> MenuRoute(onAppSettings, onSettings, onBackups, onStyle, onAutopay, onCategories,
                onCharts, onImport, { onPage(2) })
        }
    }
}

@Composable
private fun BudgetBar(selected: Int, onSelect: (Int) -> Unit) {
    val palette = LocalPalette.current
    val items = listOf(
        "Расходы" to Icons.Outlined.ArrowDownward,
        "Доходы" to Icons.Outlined.ArrowUpward,
        "Счета" to Icons.Outlined.AccountBalanceWallet,
        "Капитал" to Icons.Outlined.ShowChart,
        "Меню" to Icons.Outlined.Menu,
    )
    BoxWithConstraints(Modifier.fillMaxWidth().background(palette.nav).navigationBarsPadding()) {
        val labelSize = (maxWidth.value / 30f / LocalDensity.current.fontScale).coerceIn(8f, 11f)
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp)) {
            items.forEachIndexed { index, (label, icon) ->
                val on = selected == index
                val ink = if (on) palette.navSelectedInk else palette.muted
                Column(Modifier.weight(1f).heightIn(min = 48.dp)
                    .selectable(selected = on, role = Role.Tab, onClick = { onSelect(index) }),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center) {
                    Box(Modifier.size(54.dp, 30.dp).clip(RoundedCornerShape(16.dp))
                        .background(if (on) palette.navSelected else palette.nav), contentAlignment = Alignment.Center) {
                        Icon(icon, null, tint = ink, modifier = Modifier.size(22.dp))
                    }
                    Text(label, color = ink, fontSize = labelSize.sp, lineHeight = (labelSize + 3).sp,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
                }
            }
        }
    }
}
