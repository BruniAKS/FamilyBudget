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
import ru.familybudget.core.model.OperationType

class DesignShotsV11Narrow {
    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig.NEXUS_5.copy(screenWidth = 360, screenHeight = 780, xdpi = 160, ydpi = 160, density = Density.MEDIUM),
        theme = "android:Theme.Material.Light.NoActionBar",
    )

    @Test fun expensesDark() = shot("expenses_dark_narrow", ThemeMode.DARK) { MoneyTabPreview(OperationType.EXPENSE) }
    @Test fun expensesLight() = shot("expenses_light_narrow", ThemeMode.LIGHT) { MoneyTabPreview(OperationType.EXPENSE) }
    @Test fun expensesRedDark() = shot("expenses_red_dark_narrow", ThemeMode.DARK) { MoneyTabPreview(OperationType.EXPENSE, negative = true) }
    @Test fun expensesRedLight() = shot("expenses_red_light_narrow", ThemeMode.LIGHT) { MoneyTabPreview(OperationType.EXPENSE, negative = true) }
    @Test fun incomeDark() = shot("income_dark_narrow", ThemeMode.DARK) { MoneyTabPreview(OperationType.INCOME) }
    @Test fun incomeLight() = shot("income_light_narrow", ThemeMode.LIGHT) { MoneyTabPreview(OperationType.INCOME) }
    @Test fun reportDark() = shot("report_dark_narrow", ThemeMode.DARK) { ReportsHubPreview(OperationType.EXPENSE, false) }
    @Test fun reportLight() = shot("report_light_narrow", ThemeMode.LIGHT) { ReportsHubPreview(OperationType.EXPENSE, false) }
    @Test fun budgetDark() = shot("budget_dark_narrow", ThemeMode.DARK) { ReportsHubPreview(OperationType.EXPENSE, true) }
    @Test fun budgetLight() = shot("budget_light_narrow", ThemeMode.LIGHT) { ReportsHubPreview(OperationType.EXPENSE, true) }
    @Test fun accountsDark() = shot("accounts_dark_narrow", ThemeMode.DARK) { AccountsTabPreview() }
    @Test fun accountsLight() = shot("accounts_light_narrow", ThemeMode.LIGHT) { AccountsTabPreview() }
    @Test fun capitalDark() = shot("capital_credit_dark_narrow", ThemeMode.DARK) { CapitalPreview(withCredit = true) }
    @Test fun capitalLight() = shot("capital_credit_light_narrow", ThemeMode.LIGHT) { CapitalPreview(withCredit = true) }
    @Test fun menuDark() = shot("menu_dark_narrow", ThemeMode.DARK) { MenuPreview() }
    @Test fun menuLight() = shot("menu_light_narrow", ThemeMode.LIGHT) { MenuPreview() }
    @Test fun autopayDark() = shot("autopay_dark_narrow", ThemeMode.DARK) { AutopayPreview() }
    @Test fun autopayLight() = shot("autopay_light_narrow", ThemeMode.LIGHT) { AutopayPreview() }
    @Test fun chartsDark() = shot("charts_dark_narrow", ThemeMode.DARK) { ChartsPreview() }
    @Test fun chartsLight() = shot("charts_light_narrow", ThemeMode.LIGHT) { ChartsPreview() }

    private fun shot(name: String, mode: ThemeMode, content: @Composable () -> Unit) {
        paparazzi.snapshot(name) { BudgetTheme(mode) { Box(Modifier.fillMaxSize()) { content() } } }
    }
}

class DesignShotsV11Wide {
    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig.PIXEL_C.copy(screenWidth = 923, screenHeight = 1024, xdpi = 160, ydpi = 160, density = Density.MEDIUM),
        theme = "android:Theme.Material.Light.NoActionBar",
    )

    @Test fun expensesDark() = shot("expenses_dark_wide", ThemeMode.DARK) { MoneyTabPreview(OperationType.EXPENSE) }
    @Test fun expensesLight() = shot("expenses_light_wide", ThemeMode.LIGHT) { MoneyTabPreview(OperationType.EXPENSE) }
    @Test fun expensesRedDark() = shot("expenses_red_dark_wide", ThemeMode.DARK) { MoneyTabPreview(OperationType.EXPENSE, negative = true) }
    @Test fun expensesRedLight() = shot("expenses_red_light_wide", ThemeMode.LIGHT) { MoneyTabPreview(OperationType.EXPENSE, negative = true) }
    @Test fun incomeDark() = shot("income_dark_wide", ThemeMode.DARK) { MoneyTabPreview(OperationType.INCOME) }
    @Test fun incomeLight() = shot("income_light_wide", ThemeMode.LIGHT) { MoneyTabPreview(OperationType.INCOME) }
    @Test fun reportDark() = shot("report_dark_wide", ThemeMode.DARK) { ReportsHubPreview(OperationType.EXPENSE, false) }
    @Test fun reportLight() = shot("report_light_wide", ThemeMode.LIGHT) { ReportsHubPreview(OperationType.EXPENSE, false) }
    @Test fun budgetDark() = shot("budget_dark_wide", ThemeMode.DARK) { ReportsHubPreview(OperationType.EXPENSE, true) }
    @Test fun budgetLight() = shot("budget_light_wide", ThemeMode.LIGHT) { ReportsHubPreview(OperationType.EXPENSE, true) }
    @Test fun accountsDark() = shot("accounts_dark_wide", ThemeMode.DARK) { AccountsTabPreview() }
    @Test fun accountsLight() = shot("accounts_light_wide", ThemeMode.LIGHT) { AccountsTabPreview() }
    @Test fun capitalDark() = shot("capital_credit_dark_wide", ThemeMode.DARK) { CapitalPreview(withCredit = true) }
    @Test fun capitalLight() = shot("capital_credit_light_wide", ThemeMode.LIGHT) { CapitalPreview(withCredit = true) }
    @Test fun menuDark() = shot("menu_dark_wide", ThemeMode.DARK) { MenuPreview() }
    @Test fun menuLight() = shot("menu_light_wide", ThemeMode.LIGHT) { MenuPreview() }
    @Test fun autopayDark() = shot("autopay_dark_wide", ThemeMode.DARK) { AutopayPreview() }
    @Test fun autopayLight() = shot("autopay_light_wide", ThemeMode.LIGHT) { AutopayPreview() }
    @Test fun chartsDark() = shot("charts_dark_wide", ThemeMode.DARK) { ChartsPreview() }
    @Test fun chartsLight() = shot("charts_light_wide", ThemeMode.LIGHT) { ChartsPreview() }

    private fun shot(name: String, mode: ThemeMode, content: @Composable () -> Unit) {
        paparazzi.snapshot(name) { BudgetTheme(mode) { Box(Modifier.fillMaxSize()) { content() } } }
    }
}
