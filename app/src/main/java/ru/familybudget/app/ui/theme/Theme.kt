package ru.familybudget.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.Shapes
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp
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
    val accountTile: Color = if (dark) Color(0xFF263043) else Color(0xFFD6E4EF),
    val calcExpenseKey: Color = Color(0xFFE4E0F0),
    val calcExpenseKeyInk: Color = Color(0xFF1F1D2B),
    val calcIncomeKey: Color = Color(0xFFD8EBE0),
    val calcIncomeKeyInk: Color = Color(0xFF142E22),
    val calcOpKey: Color = Color(0xFFEAE4DA),
)

internal val LightPalette = BudgetPalette(
    page = Color(0xFFF1F4F9),
    card = Color(0xFFFFFFFF),
    ink = Color(0xFF172338),
    muted = Color(0xFF506178),
    incomeBg = Color(0xFFD7EFE7),
    incomeFg = Color(0xFF005749),
    expenseBg = Color(0xFFFBE2DE),
    expenseFg = Color(0xFF932F26),
    amountBg = Color(0xFFDDEAF5),
    nav = Color(0xFFFFFFFF),
    navSelected = Color(0xFFBDD5E8),
    navSelectedInk = Color(0xFF005747),
    button = Color(0xFF006C5A),
    buttonInk = Color(0xFFFFFFFF),
    line = Color(0xFFCCD7E4),
    positive = Color(0xFF006C5A),
    negative = Color(0xFFAC342B),
    capitalBg = Color(0xFFDDEAF5),
    sheet = Color(0xFFFFFFFF),
    dark = false,
    calcExpenseKey = Color(0xFFC6D9E8),
    calcExpenseKeyInk = Color(0xFF172338),
    calcIncomeKey = Color(0xFFC6D9E8),
    calcIncomeKeyInk = Color(0xFF172338),
    calcOpKey = Color(0xFFA9C6DE),
)

val LocalPalette = staticCompositionLocalOf { LightPalette }

val LocalButtonShape = staticCompositionLocalOf { ButtonShape.SQUARE }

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

internal val DarkPalette = BudgetPalette(
    page = Color(0xFF10141E),
    card = Color(0xFF1C2230),
    ink = Color(0xFFF5F6FC),
    muted = Color(0xFFADBACB),
    incomeBg = Color(0xFF193A36),
    incomeFg = Color(0xFF72E4C2),
    expenseBg = Color(0xFF41272F),
    expenseFg = Color(0xFFFFA699),
    amountBg = Color(0xFF203B40),
    nav = Color(0xFF1C2230),
    navSelected = Color(0xFF254945),
    navSelectedInk = Color(0xFF72E4C2),
    button = Color(0xFF72E4C2),
    buttonInk = Color(0xFF0B3028),
    line = Color(0xFF344155),
    positive = Color(0xFF72E4C2),
    negative = Color(0xFFFFA699),
    capitalBg = Color(0xFF232F43),
    sheet = Color(0xFF1C2230),
    dark = true,
    calcExpenseKey = Color(0xFF222C3D),
    calcExpenseKeyInk = Color(0xFFF5F6FC),
    calcIncomeKey = Color(0xFF222C3D),
    calcIncomeKeyInk = Color(0xFFF5F6FC),
    calcOpKey = Color(0xFF30415C),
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
    buttonShape: ButtonShape = ButtonShape.SQUARE,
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
            outline = palette.muted,
            onSurfaceVariant = palette.muted,
            error = palette.negative,
        )
    } else {
        lightColorScheme(
            background = palette.page,
            surface = palette.card,
            primary = palette.button,
            onPrimary = palette.buttonInk,
            onBackground = palette.ink,
            onSurface = palette.ink,
            surfaceVariant = palette.accountTile,
            outline = palette.muted,
            onSurfaceVariant = palette.muted,
            error = palette.negative,
        )
    }
    val density = LocalDensity.current
    CompositionLocalProvider(
        LocalPalette provides palette,
        LocalButtonShape provides buttonShape,
        LocalDensity provides Density(density.density, density.fontScale * fontScale),
    ) {
        val radius = if (buttonShape == ButtonShape.ROUND) 28.dp else 14.dp
        MaterialTheme(colorScheme = scheme, typography = AppType,
            shapes = Shapes(small = RoundedCornerShape(radius), medium = RoundedCornerShape(radius)), content = content)
    }
}
