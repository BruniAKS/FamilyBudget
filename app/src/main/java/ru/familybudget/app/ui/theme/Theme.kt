package ru.familybudget.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import ru.familybudget.app.R
import ru.familybudget.app.data.ButtonShape
import ru.familybudget.app.data.ThemeMode

data class BudgetPalette(
    val page: Color,
    val card: Color,
    val ink: Color,
    val muted: Color,
    val incomeBg: Color,
    val incomeFg: Color,
    val expenseBg: Color,
    val expenseFg: Color,
    val amountBg: Color,
    val nav: Color,
    val navSelected: Color,
    val navSelectedInk: Color,
    val button: Color,
    val buttonInk: Color,
    val line: Color,
    val positive: Color,
    val negative: Color,
    val capitalBg: Color,
    val sheet: Color,
    val dark: Boolean,
    val calcExpenseKey: Color = Color(0xFFE4E0F0),
    val calcExpenseKeyInk: Color = Color(0xFF1F1D2B),
    val calcIncomeKey: Color = Color(0xFFD8EBE0),
    val calcIncomeKeyInk: Color = Color(0xFF142E22),
    val calcOpKey: Color = Color(0xFFEAE4DA),
)

private val LightPalette = BudgetPalette(
    page = Color(0xFFFBF7F1),
    card = Color(0xFFFFFFFF),
    ink = Color(0xFF2A2833),
    muted = Color(0xFF8C8796),
    incomeBg = Color(0xFFD5F0E2),
    incomeFg = Color(0xFF2A2833),
    expenseBg = Color(0xFFFFE1D2),
    expenseFg = Color(0xFF2A2833),
    amountBg = Color(0xFFFFF0BF),
    nav = Color(0xFFFFFFFF),
    navSelected = Color(0xFF2A2833),
    navSelectedInk = Color(0xFFFFFFFF),
    button = Color(0xFF2A2833),
    buttonInk = Color(0xFFFFFFFF),
    line = Color(0xFFE7E0D6),
    positive = Color(0xFF1F7A52),
    negative = Color(0xFFC4476A),
    capitalBg = Color(0xFFE4DDFB),
    sheet = Color(0xFFFFF0BF),
    dark = false,
    calcExpenseKey = Color(0xFFE4E0F0),
    calcExpenseKeyInk = Color(0xFF1F1D2B),
    calcIncomeKey = Color(0xFFD8EBE0),
    calcIncomeKeyInk = Color(0xFF142E22),
    calcOpKey = Color(0xFFEAE4DA),
)

val LocalPalette = staticCompositionLocalOf { LightPalette }

val LocalButtonShape = staticCompositionLocalOf { ButtonShape.ROUND }

private val Nunito = FontFamily(
    Font(R.font.nunito_regular, FontWeight.Normal),
    Font(R.font.nunito_semibold, FontWeight.Medium),
    Font(R.font.nunito_semibold, FontWeight.SemiBold),
    Font(R.font.nunito_semibold, FontWeight.Bold),
)

private val AppType = Typography(
    displayLarge = TextStyle(fontFamily = Nunito, fontWeight = FontWeight.SemiBold, fontSize = 40.sp),
    headlineLarge = TextStyle(fontFamily = Nunito, fontWeight = FontWeight.SemiBold, fontSize = 32.sp),
    headlineMedium = TextStyle(fontFamily = Nunito, fontWeight = FontWeight.SemiBold, fontSize = 24.sp),
    titleLarge = TextStyle(fontFamily = Nunito, fontWeight = FontWeight.SemiBold, fontSize = 20.sp),
    titleMedium = TextStyle(fontFamily = Nunito, fontWeight = FontWeight.SemiBold, fontSize = 16.sp),
    titleSmall = TextStyle(fontFamily = Nunito, fontWeight = FontWeight.SemiBold, fontSize = 14.sp),
    bodyLarge = TextStyle(fontFamily = Nunito, fontWeight = FontWeight.Normal, fontSize = 16.sp),
    bodyMedium = TextStyle(fontFamily = Nunito, fontWeight = FontWeight.Normal, fontSize = 14.sp),
    bodySmall = TextStyle(fontFamily = Nunito, fontWeight = FontWeight.Normal, fontSize = 12.sp),
    labelLarge = TextStyle(fontFamily = Nunito, fontWeight = FontWeight.SemiBold, fontSize = 14.sp),
    labelMedium = TextStyle(fontFamily = Nunito, fontWeight = FontWeight.SemiBold, fontSize = 12.sp),
    labelSmall = TextStyle(fontFamily = Nunito, fontWeight = FontWeight.SemiBold, fontSize = 11.sp),
)

private val DarkPalette = BudgetPalette(
    page = Color(0xFF16141C),
    card = Color(0xFF22202A),
    ink = Color(0xFFF3EEE6),
    muted = Color(0xFFB4AEC0),
    incomeBg = Color(0xFF1E332C),
    incomeFg = Color(0xFFF3EEE6),
    expenseBg = Color(0xFF3E2C28),
    expenseFg = Color(0xFFF3EEE6),
    amountBg = Color(0xFF3A3320),
    nav = Color(0xFF22202A),
    navSelected = Color(0xFFF3EEE6),
    navSelectedInk = Color(0xFF1C1A22),
    button = Color(0xFFF3EEE6),
    buttonInk = Color(0xFF1C1A22),
    line = Color(0xFF3A3644),
    positive = Color(0xFF6BC49A),
    negative = Color(0xFFFF9BB8),
    capitalBg = Color(0xFF2C2840),
    sheet = Color(0xFF3A3320),
    dark = true,
    calcExpenseKey = Color(0xFF33364A),
    calcExpenseKeyInk = Color(0xFFF3EEE6),
    calcIncomeKey = Color(0xFF233B31),
    calcIncomeKeyInk = Color(0xFFF3EEE6),
    calcOpKey = Color(0xFF2E2C36),
)

private val AmoledPalette = BudgetPalette(
    page = Color(0xFF000000),
    card = Color(0xFF121216),
    ink = Color(0xFFF3EEE6),
    muted = Color(0xFFB4AEC0),
    incomeBg = Color(0xFF1A2E26),
    incomeFg = Color(0xFFF3EEE6),
    expenseBg = Color(0xFF241E22),
    expenseFg = Color(0xFFF3EEE6),
    amountBg = Color(0xFF2A2418),
    nav = Color(0xFF121216),
    navSelected = Color(0xFFF3EEE6),
    navSelectedInk = Color(0xFF000000),
    button = Color(0xFFF3EEE6),
    buttonInk = Color(0xFF000000),
    line = Color(0xFF262630),
    positive = Color(0xFF6BC49A),
    negative = Color(0xFFFF9BB8),
    capitalBg = Color(0xFF1E1C2A),
    sheet = Color(0xFF1E1A14),
    dark = true,
    calcExpenseKey = Color(0xFF242838),
    calcExpenseKeyInk = Color(0xFFF3EEE6),
    calcIncomeKey = Color(0xFF1A2E26),
    calcIncomeKeyInk = Color(0xFFF3EEE6),
    calcOpKey = Color(0xFF1E1E26),
)

@Composable
fun BudgetTheme(
    mode: ThemeMode,
    fontScale: Float = 1f,
    amoledBlack: Boolean = false,
    buttonShape: ButtonShape = ButtonShape.ROUND,
    content: @Composable () -> Unit,
) {
    val dark = when (mode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val palette = when {
        dark && amoledBlack -> AmoledPalette
        dark -> DarkPalette
        else -> LightPalette
    }
    val scheme = if (dark) {
        darkColorScheme(
            background = palette.page,
            surface = palette.card,
            primary = palette.button,
            onPrimary = palette.buttonInk,
            onBackground = palette.ink,
            onSurface = palette.ink,
            surfaceVariant = if (amoledBlack) Color(0xFF1A1A20) else Color(0xFF24242E),
            outline = palette.line,
        )
    } else {
        lightColorScheme(
            background = palette.page,
            surface = palette.card,
            primary = palette.button,
            onPrimary = palette.buttonInk,
            onBackground = palette.ink,
            onSurface = palette.ink,
            surfaceVariant = Color(0xFFF7F1E6),
            outline = palette.line,
        )
    }
    val density = LocalDensity.current
    CompositionLocalProvider(
        LocalPalette provides palette,
        LocalButtonShape provides buttonShape,
        LocalDensity provides Density(density.density, density.fontScale * fontScale),
    ) {
        MaterialTheme(colorScheme = scheme, typography = AppType, content = content)
    }
}
