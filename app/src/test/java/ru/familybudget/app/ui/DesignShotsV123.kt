package ru.familybudget.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.android.resources.Density
import org.junit.Rule
import org.junit.Test
import ru.familybudget.app.data.Ledger
import ru.familybudget.app.data.ThemeMode
import ru.familybudget.app.ui.theme.BudgetTheme
import ru.familybudget.app.ui.theme.LocalPalette
import ru.familybudget.core.model.Category
import ru.familybudget.core.model.CategoryGroup
import ru.familybudget.core.model.CategoryKind

class DesignShotsV123Phone {
    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig.NEXUS_5.copy(screenWidth = 360, screenHeight = 780, xdpi = 160, ydpi = 160, density = Density.MEDIUM),
        theme = "android:Theme.Material.Light.NoActionBar",
    )

    @Test fun capital10mPhoneDark() = shot("v123_capital_10m_phone_dark", ThemeMode.DARK) {
        CapitalPreviewLarge(
            netAmountKopecks = 10_067_446_60L,
            monthDeltaKopecks = -34_553_40L,
            yearDeltaKopecks = -34_553_40L,
        )
    }

    @Test fun capital999mPhoneDark() = shot("v123_capital_999m_phone_dark", ThemeMode.DARK) {
        CapitalPreviewLarge(
            netAmountKopecks = 999_888_777_50L,
            monthDeltaKopecks = -12_345_678_90L,
            yearDeltaKopecks = 45_678_901_20L,
        )
    }

    @Test fun categoriesPhoneDark() = shot("v123_categories_phone_dark", ThemeMode.DARK) {
        CategoriesLongRussianPreview()
    }

    @Test fun calcExprPhoneDark() = shot("v123_calc_expr_phone_dark", ThemeMode.DARK) {
        val palette = LocalPalette.current
        Box(Modifier.fillMaxSize().background(palette.page).padding(16.dp)) {
            Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(palette.amountBg).padding(16.dp)) {
                CalculatorExpressionDisplay("520 + 2360 + 410 + 1850 + 95")
            }
        }
    }

    @Test fun iconPickerPhoneDark() = shot("v123_icon_picker_phone_dark", ThemeMode.DARK) {
        IconAndColorPickerBody(initialIconKey = "paw", initialColorIdx = 7, onDismiss = {}, onConfirm = { _, _ -> })
    }

    @Test fun iconPickerPhoneLight() = shot("v123_icon_picker_phone_light", ThemeMode.LIGHT) {
        IconAndColorPickerBody(initialIconKey = "paw", initialColorIdx = 7, onDismiss = {}, onConfirm = { _, _ -> })
    }

    private fun shot(name: String, mode: ThemeMode, content: @Composable () -> Unit) {
        paparazzi.snapshot(name) { BudgetTheme(mode) { Box(Modifier.fillMaxSize()) { content() } } }
    }
}

class DesignShotsV123Wide {
    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig.PIXEL_C.copy(screenWidth = 923, screenHeight = 1024, xdpi = 160, ydpi = 160, density = Density.MEDIUM),
        theme = "android:Theme.Material.Light.NoActionBar",
    )

    @Test fun capital10mWideDark() = shot("v123_capital_10m_wide_dark", ThemeMode.DARK) {
        CapitalPreviewLarge(
            netAmountKopecks = 10_067_446_60L,
            monthDeltaKopecks = -34_553_40L,
            yearDeltaKopecks = -34_553_40L,
        )
    }

    @Test fun categoriesWideDark() = shot("v123_categories_wide_dark", ThemeMode.DARK) {
        CategoriesLongRussianPreview()
    }

    private fun shot(name: String, mode: ThemeMode, content: @Composable () -> Unit) {
        paparazzi.snapshot(name) { BudgetTheme(mode) { Box(Modifier.fillMaxSize()) { content() } } }
    }
}

@Composable
private fun CategoriesLongRussianPreview() {
    val base = previewLedger()
    val groups = listOf(
        CategoryGroup("g1", "ЖИВОТНЫЕ", CategoryKind.EXPENSE, "paw", 7, 0, false),
        CategoryGroup("g2", "ПОДАРКИ", CategoryKind.EXPENSE, "gift", 8, 1, false),
    )
    val cats = listOf(
        Category("c1", "ПИТАНИЕ", CategoryKind.EXPENSE, "", "food", 0L, 0L, false, 0, groupId = "g1", iconKey = "cart", colorIdx = 0),
        Category("c2", "Здоровье", CategoryKind.EXPENSE, "", "health", 0L, 0L, false, 1, groupId = "g1", iconKey = "heart", colorIdx = 3),
        Category("c3", "Мат.помощь", CategoryKind.EXPENSE, "", "wallet", 0L, 0L, false, 2, groupId = "g2", iconKey = "wallet", colorIdx = 2),
        Category("c4", "Развлечения", CategoryKind.EXPENSE, "", "star", 0L, 0L, false, 3, groupId = "g2", iconKey = "star", colorIdx = 4),
        Category("c5", "Внеплановые", CategoryKind.EXPENSE, "", "bolt", 0L, 0L, false, 4, groupId = null, iconKey = "bolt", colorIdx = 6),
        Category("c6", "Коммунальные", CategoryKind.EXPENSE, "", "home", 0L, 0L, false, 5, groupId = null, iconKey = "home", colorIdx = 1),
        Category("c7", "Транспорт", CategoryKind.EXPENSE, "", "car", 0L, 0L, false, 6, groupId = null, iconKey = "car", colorIdx = 5),
        Category("c8", "Одежда", CategoryKind.EXPENSE, "", "tag", 0L, 0L, false, 7, groupId = null, iconKey = "tag", colorIdx = 7),
    )
    val ledger: Ledger = base.copy(categoryGroups = groups, categories = cats)
    CategoriesManagerBody(
        ledger = ledger,
        initialKind = CategoryKind.EXPENSE,
        onBack = {},
        onSaveGroup = { _, _, _, _, _, _ -> },
        onSaveCategory = { _, _, _, _, _, _, _ -> },
        onArchiveGroup = {},
        onArchiveCategory = {},
        onCreateGroupWithCategories = { _, _, _, _, _ -> },
        onMoveCategoryToGroup = { _, _ -> },
    )
}