package ru.familybudget.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.android.resources.Density
import org.junit.Rule
import org.junit.Test
import ru.familybudget.app.data.ThemeMode
import ru.familybudget.app.ui.theme.BudgetTheme
import java.time.YearMonth

class DesignShotsPhone {
    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig.PIXEL_5.copy(screenHeight = 2400),
        theme = "android:Theme.Material.Light.NoActionBar",
    )

    @Test fun homeDark() = frame("home_dark_1080x2400", ThemeMode.DARK) { HomeScreen(previewLedger(), YearMonth.of(2027, 6), {}, {}, {}, {}, {}, {}, {}, {}, {}, {}) }
    @Test fun homeLight() = frame("home_light_1080x2400", ThemeMode.LIGHT) { HomeScreen(previewLedger(), YearMonth.of(2027, 6), {}, {}, {}, {}, {}, {}, {}, {}, {}, {}) }
    @Test fun entryDark() = frame("entry_dark_1080x2400", ThemeMode.DARK) { EntryPreview(EntryShot.EMPTY) }
    @Test fun entryLight() = frame("entry_light_1080x2400", ThemeMode.LIGHT) { EntryPreview(EntryShot.EMPTY) }
    @Test fun entryExprDark() = frame("entry_expr_dark_1080x2400", ThemeMode.DARK) { EntryPreview(EntryShot.EXPRESSION) }
    @Test fun entryExprLight() = frame("entry_expr_light_1080x2400", ThemeMode.LIGHT) { EntryPreview(EntryShot.EXPRESSION) }
    @Test fun entryCategoriesDark() = frame("entry_categories_dark_1080x2400", ThemeMode.DARK) { EntryPreview(EntryShot.CATEGORIES) }
    @Test fun entryCategoriesLight() = frame("entry_categories_light_1080x2400", ThemeMode.LIGHT) { EntryPreview(EntryShot.CATEGORIES) }
    @Test fun entryDateDark() = frame("entry_date_dark_1080x2400", ThemeMode.DARK) { EntryPreview(EntryShot.DATE) }
    @Test fun entryDateLight() = frame("entry_date_light_1080x2400", ThemeMode.LIGHT) { EntryPreview(EntryShot.DATE) }
    @Test fun entryCommentDark() = frame("entry_comment_dark_1080x2400", ThemeMode.DARK) { EntryPreview(EntryShot.COMMENT) }
    @Test fun entryCommentLight() = frame("entry_comment_light_1080x2400", ThemeMode.LIGHT) { EntryPreview(EntryShot.COMMENT) }
    @Test fun entrySavedExpenseDark() = frame("entry_saved_expense_dark_1080x2400", ThemeMode.DARK) { EntryPreview(EntryShot.SAVED_EXPENSE) }
    @Test fun entrySavedExpenseLight() = frame("entry_saved_expense_light_1080x2400", ThemeMode.LIGHT) { EntryPreview(EntryShot.SAVED_EXPENSE) }
    @Test fun entrySavedIncomeDark() = frame("entry_saved_income_dark_1080x2400", ThemeMode.DARK) { EntryPreview(EntryShot.SAVED_INCOME) }
    @Test fun capitalFlatDark() = frame("capital_flat_dark_1080x2400", ThemeMode.DARK) {
        CapitalPreview(series = listOf(973_039_800L), monthDelta = -1_960_200L)
    }
    @Test fun limitsDark() = frame("limits_dark_1080x2400", ThemeMode.DARK) { LimitsPreview() }
    @Test fun limitsLight() = frame("limits_light_1080x2400", ThemeMode.LIGHT) { LimitsPreview() }
    @Test fun capitalDark() = frame("capital_dark_1080x2400", ThemeMode.DARK) { CapitalPreview() }
    @Test fun capitalLight() = frame("capital_light_1080x2400", ThemeMode.LIGHT) { CapitalPreview() }
    @Test fun reportsDark() = frame("reports_dark_1080x2400", ThemeMode.DARK) { ReportsPreview() }
    @Test fun reportsLight() = frame("reports_light_1080x2400", ThemeMode.LIGHT) { ReportsPreview() }

    private fun frame(name: String, mode: ThemeMode, content: @Composable () -> Unit) {
        paparazzi.snapshot(name) { BudgetTheme(mode) { Box(Modifier.fillMaxSize()) { content() } } }
    }
}

class DesignShotsSmall {
    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig.NEXUS_5.copy(
            screenWidth = 720,
            screenHeight = 1280,
            xdpi = 320,
            ydpi = 320,
            density = Density.XHIGH,
        ),
        theme = "android:Theme.Material.Light.NoActionBar",
    )

    @Test fun homeDark() = frame("home_dark_720x1280", ThemeMode.DARK)
    @Test fun homeLight() = frame("home_light_720x1280", ThemeMode.LIGHT)
    @Test fun entryDark() = frame("entry_dark_720x1280", ThemeMode.DARK)
    @Test fun entryLight() = frame("entry_light_720x1280", ThemeMode.LIGHT)
    @Test fun entryExprDark() = frame("entry_expr_dark_720x1280", ThemeMode.DARK)
    @Test fun entryExprLight() = frame("entry_expr_light_720x1280", ThemeMode.LIGHT)
    @Test fun entryCategoriesDark() = frame("entry_categories_dark_720x1280", ThemeMode.DARK)
    @Test fun entryCategoriesLight() = frame("entry_categories_light_720x1280", ThemeMode.LIGHT)
    @Test fun entryDateDark() = frame("entry_date_dark_720x1280", ThemeMode.DARK)
    @Test fun entryDateLight() = frame("entry_date_light_720x1280", ThemeMode.LIGHT)
    @Test fun entryCommentDark() = frame("entry_comment_dark_720x1280", ThemeMode.DARK)
    @Test fun entryCommentLight() = frame("entry_comment_light_720x1280", ThemeMode.LIGHT)
    @Test fun limitsDark() = frame("limits_dark_720x1280", ThemeMode.DARK)
    @Test fun limitsLight() = frame("limits_light_720x1280", ThemeMode.LIGHT)
    @Test fun capitalDark() = frame("capital_dark_720x1280", ThemeMode.DARK)
    @Test fun capitalLight() = frame("capital_light_720x1280", ThemeMode.LIGHT)
    @Test fun reportsDark() = frame("reports_dark_720x1280", ThemeMode.DARK)
    @Test fun reportsLight() = frame("reports_light_720x1280", ThemeMode.LIGHT)

    private fun frame(name: String, mode: ThemeMode) {
        paparazzi.snapshot(name) {
            BudgetTheme(mode) {
                Box(Modifier.fillMaxSize()) {
                    when {
                        name.startsWith("home") -> HomeScreen(previewLedger(), YearMonth.of(2027, 6), {}, {}, {}, {}, {}, {}, {}, {}, {}, {})
                        name.startsWith("entry_expr") -> EntryPreview(EntryShot.EXPRESSION)
                        name.startsWith("entry_categories") -> EntryPreview(EntryShot.CATEGORIES)
                        name.startsWith("entry_date") -> EntryPreview(EntryShot.DATE)
                        name.startsWith("entry_comment") -> EntryPreview(EntryShot.COMMENT)
                        name.startsWith("entry_saved_income") -> EntryPreview(EntryShot.SAVED_INCOME)
                        name.startsWith("entry_saved_expense") -> EntryPreview(EntryShot.SAVED_EXPENSE)
                        name.startsWith("entry") -> EntryPreview(EntryShot.EMPTY)
                        name.startsWith("limits") -> LimitsPreview()
                        name.startsWith("capital") -> CapitalPreview()
                        else -> ReportsPreview()
                    }
                }
            }
        }
    }
}

class DesignShotsFold {
    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig.PIXEL_C.copy(
            screenWidth = 923,
            screenHeight = 1024,
            xdpi = 160,
            ydpi = 160,
            density = Density.MEDIUM,
        ),
        theme = "android:Theme.Material.Light.NoActionBar",
    )

    @Test fun homeDark() = frame("home_dark_fold", ThemeMode.DARK) { HomeScreen(previewLedger(), YearMonth.of(2027, 6), {}, {}, {}, {}, {}, {}, {}, {}, {}, {}) }
    @Test fun homeLight() = frame("home_light_fold", ThemeMode.LIGHT) { HomeScreen(previewLedger(), YearMonth.of(2027, 6), {}, {}, {}, {}, {}, {}, {}, {}, {}, {}) }
    @Test fun limitsDark() = frame("limits_dark_fold", ThemeMode.DARK) { LimitsPreview() }
    @Test fun limitsLight() = frame("limits_light_fold", ThemeMode.LIGHT) { LimitsPreview() }
    @Test fun entrySavedExpenseDark() = frame("entry_saved_expense_dark_fold", ThemeMode.DARK) { EntryPreview(EntryShot.SAVED_EXPENSE) }
    @Test fun entrySavedIncomeDark() = frame("entry_saved_income_dark_fold", ThemeMode.DARK) { EntryPreview(EntryShot.SAVED_INCOME) }
    @Test fun entrySavedExpenseLight() = frame("entry_saved_expense_light_fold", ThemeMode.LIGHT) { EntryPreview(EntryShot.SAVED_EXPENSE) }
    @Test fun capitalDark() = frame("capital_dark_fold", ThemeMode.DARK) { CapitalPreview() }
    @Test fun capitalLight() = frame("capital_light_fold", ThemeMode.LIGHT) { CapitalPreview() }
    @Test fun capitalFlatDark() = frame("capital_flat_dark_fold", ThemeMode.DARK) {
        CapitalPreview(series = listOf(973_039_800L), monthDelta = -1_960_200L)
    }
    @Test fun reportsDark() = frame("reports_dark_fold", ThemeMode.DARK) { ReportsPreview() }
    @Test fun reportsLight() = frame("reports_light_fold", ThemeMode.LIGHT) { ReportsPreview() }

    private fun frame(name: String, mode: ThemeMode, content: @Composable () -> Unit) {
        paparazzi.snapshot(name) { BudgetTheme(mode) { Box(Modifier.fillMaxSize()) { content() } } }
    }
}

class DesignShotsOps {
    @get:Rule
    val wide = Paparazzi(
        deviceConfig = DeviceConfig.PIXEL_C.copy(screenWidth = 923, screenHeight = 1024, xdpi = 160, ydpi = 160, density = Density.MEDIUM),
        theme = "android:Theme.Material.Light.NoActionBar",
    )

    @Test fun operationsDark() = wide.snapshot("operations_dark_fold") {
        BudgetTheme(ThemeMode.DARK) { OperationsPreview(false) }
    }

    @Test fun operationsSwipeDark() = wide.snapshot("operations_swipe_dark_fold") {
        BudgetTheme(ThemeMode.DARK) { OperationsPreview(true) }
    }

    @Test fun editDark() = wide.snapshot("edit_dark_fold") {
        BudgetTheme(ThemeMode.DARK) { EditOperationPreview() }
    }

    @Test fun entryWideDark() = wide.snapshot("entry_wide_dark_fold") {
        BudgetTheme(ThemeMode.DARK) { EntryPreview(EntryShot.EMPTY) }
    }
}

class DesignShotsEntryNarrow {
    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig.NEXUS_5.copy(screenWidth = 330, screenHeight = 860, xdpi = 160, ydpi = 160, density = Density.MEDIUM),
        theme = "android:Theme.Material.Light.NoActionBar",
    )

    @Test fun entryLight() = paparazzi.snapshot("entry_light_narrow_tall") {
        BudgetTheme(ThemeMode.LIGHT) { EntryPreview(EntryShot.EMPTY) }
    }

    @Test fun entryDark() = paparazzi.snapshot("entry_dark_narrow_tall") {
        BudgetTheme(ThemeMode.DARK) { EntryPreview(EntryShot.EMPTY) }
    }
}

class DesignShotsNarrow {
    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig.NEXUS_5.copy(
            screenWidth = 330,
            screenHeight = 740,
            xdpi = 160,
            ydpi = 160,
            density = Density.MEDIUM,
        ),
        theme = "android:Theme.Material.Light.NoActionBar",
    )

    @Test fun homeDark() = frame("home_dark_narrow", ThemeMode.DARK) { HomeScreen(previewLedger(), YearMonth.of(2027, 6), {}, {}, {}, {}, {}, {}, {}, {}, {}, {}) }
    @Test fun homeLight() = frame("home_light_narrow", ThemeMode.LIGHT) { HomeScreen(previewLedger(), YearMonth.of(2027, 6), {}, {}, {}, {}, {}, {}, {}, {}, {}, {}) }
    @Test fun limitsDark() = frame("limits_dark_narrow", ThemeMode.DARK) { LimitsPreview() }
    @Test fun limitsLight() = frame("limits_light_narrow", ThemeMode.LIGHT) { LimitsPreview() }
    @Test fun entryDark() = frame("entry_dark_narrow", ThemeMode.DARK) { EntryPreview(EntryShot.EMPTY) }
    @Test fun entrySavedExpenseDark() = frame("entry_saved_expense_dark_narrow", ThemeMode.DARK) { EntryPreview(EntryShot.SAVED_EXPENSE) }
    @Test fun entrySavedExpenseLight() = frame("entry_saved_expense_light_narrow", ThemeMode.LIGHT) { EntryPreview(EntryShot.SAVED_EXPENSE) }
    @Test fun capitalDark() = frame("capital_dark_narrow", ThemeMode.DARK) { CapitalPreview() }
    @Test fun capitalLight() = frame("capital_light_narrow", ThemeMode.LIGHT) { CapitalPreview() }
    @Test fun reportsDark() = frame("reports_dark_narrow", ThemeMode.DARK) { ReportsPreview() }
    @Test fun reportsLight() = frame("reports_light_narrow", ThemeMode.LIGHT) { ReportsPreview() }

    private fun frame(name: String, mode: ThemeMode, content: @Composable () -> Unit) {
        paparazzi.snapshot(name) { BudgetTheme(mode) { Box(Modifier.fillMaxSize()) { content() } } }
    }
}
