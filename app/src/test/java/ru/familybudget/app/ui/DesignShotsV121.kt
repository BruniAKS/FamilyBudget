package ru.familybudget.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.android.resources.Density
import org.junit.Rule
import org.junit.Test
import ru.familybudget.app.data.ThemeMode
import ru.familybudget.app.ui.theme.BudgetTheme
import ru.familybudget.app.ui.theme.LocalPalette
import ru.familybudget.core.model.CapitalBucket
import ru.familybudget.core.model.OperationType

class DesignShotsV121Phone {
    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig.NEXUS_5.copy(screenWidth = 360, screenHeight = 780, xdpi = 160, ydpi = 160, density = Density.MEDIUM),
        theme = "android:Theme.Material.Light.NoActionBar",
    )

    @Test fun iconPickerPhone() = shot("v121_icon_picker_phone", ThemeMode.DARK) {
        IconAndColorPickerBody(initialIconKey = "cart", initialColorIdx = 3, onDismiss = {}, onConfirm = { _, _ -> })
    }

    @Test fun categoryEditPhone() = shot("v121_category_edit_phone", ThemeMode.DARK) {
        CategoryEditBodyPreview()
    }

    @Test fun accountEditPhone() = shot("v121_account_edit_phone", ThemeMode.DARK) {
        AccountEditBodyPreview()
    }

    @Test fun reportsPhone() = shot("v121_reports_phone", ThemeMode.DARK) {
        ReportsHubPreview(OperationType.EXPENSE, false)
    }

    @Test fun capitalPhone() = shot("v121_capital_phone", ThemeMode.DARK) {
        CapitalPreview(withCredit = true)
    }

    @Test fun menuRootPhone() = shot("v121_menu_root_phone", ThemeMode.DARK) {
        MenuPreview()
    }

    @Test fun settingsPhone() = shot("v121_settings_phone", ThemeMode.DARK) {
        NewSettingsPreview()
    }

    @Test fun accountingParamsPhone() = shot("v121_accounting_params_phone", ThemeMode.DARK) {
        AccountingParamsPreview()
    }

    @Test fun backupsPhone() = shot("v121_backups_phone", ThemeMode.DARK) {
        BackupsPreview()
    }

    private fun shot(name: String, mode: ThemeMode, content: @Composable () -> Unit) {
        paparazzi.snapshot(name) { BudgetTheme(mode) { Box(Modifier.fillMaxSize()) { content() } } }
    }
}

class DesignShotsV121Wide {
    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig.PIXEL_C.copy(screenWidth = 923, screenHeight = 1024, xdpi = 160, ydpi = 160, density = Density.MEDIUM),
        theme = "android:Theme.Material.Light.NoActionBar",
    )

    @Test fun iconPickerWide() = shot("v121_icon_picker_wide", ThemeMode.DARK) {
        IconAndColorPickerBody(initialIconKey = "cart", initialColorIdx = 3, onDismiss = {}, onConfirm = { _, _ -> })
    }

    @Test fun reportsWide() = shot("v121_reports_wide", ThemeMode.DARK) {
        ReportsHubPreview(OperationType.EXPENSE, false)
    }

    @Test fun capitalWide() = shot("v121_capital_wide", ThemeMode.DARK) {
        CapitalPreview(withCredit = true)
    }

    @Test fun menuRootWide() = shot("v121_menu_root_wide", ThemeMode.DARK) {
        MenuPreview()
    }

    private fun shot(name: String, mode: ThemeMode, content: @Composable () -> Unit) {
        paparazzi.snapshot(name) { BudgetTheme(mode) { Box(Modifier.fillMaxSize()) { content() } } }
    }
}

@Composable
private fun CategoryEditBodyPreview() {
    val palette = LocalPalette.current
    Column(Modifier.fillMaxSize().background(palette.page)) {
        EditModalHeader(title = "Редактирование статьи", canSave = true, onCancel = {}, onSave = {})
        Column(Modifier.padding(16.dp)) {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(palette.card).padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CategoryIconBadge("cart", 3, size = 44.dp)
                Spacer(Modifier.width(12.dp))
                Column {
                    Text("Иконка и цвет", color = palette.ink, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                    Text("Нажмите, чтобы изменить", color = palette.muted, fontSize = 12.sp)
                }
            }
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(value = "Продукты", onValueChange = {}, label = { Text("Название") }, modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun AccountEditBodyPreview() {
    val palette = LocalPalette.current
    Column(Modifier.fillMaxSize().background(palette.page)) {
        EditModalHeader(title = "Редактирование счёта", canSave = true, onCancel = {}, onSave = {})
        Column(Modifier.padding(16.dp)) {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(palette.card).padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CategoryIconBadge("savings", 5, size = 44.dp)
                Spacer(Modifier.width(12.dp))
                Column {
                    Text("Иконка и цвет", color = palette.ink, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                    Text("Нажмите, чтобы изменить", color = palette.muted, fontSize = 12.sp)
                }
            }
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(value = "Инвестиции ВТБ", onValueChange = {}, label = { Text("Название") }, modifier = Modifier.fillMaxWidth())
            CapitalBucketSelector(selected = CapitalBucket.RESERVE, onSelect = {})
        }
    }
}
