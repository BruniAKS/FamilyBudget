package ru.familybudget.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.Undo
import androidx.compose.material.icons.outlined.BeachAccess
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.Celebration
import androidx.compose.material.icons.outlined.Checkroom
import androidx.compose.material.icons.outlined.ChildCare
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Label
import androidx.compose.material.icons.outlined.Medication
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Pets
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material.icons.outlined.PriorityHigh
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.ShowChart
import androidx.compose.material.icons.outlined.Smartphone
import androidx.compose.material.icons.outlined.Store
import androidx.compose.material.icons.outlined.TrackChanges
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material.icons.outlined.Work
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.familybudget.app.ui.theme.LocalPalette

fun iconFor(key: String): ImageVector = when (key) {
    "food" -> Icons.Outlined.Restaurant
    "home" -> Icons.Outlined.Home
    "phone" -> Icons.Outlined.Smartphone
    "car" -> Icons.Outlined.DirectionsCar
    "child" -> Icons.Outlined.ChildCare
    "health" -> Icons.Outlined.Medication
    "pets" -> Icons.Outlined.Pets
    "credit" -> Icons.Outlined.CreditCard
    "tax" -> Icons.Outlined.AccountBalance
    "travel" -> Icons.Outlined.BeachAccess
    "fun" -> Icons.Outlined.Celebration
    "hobby" -> Icons.Outlined.Palette
    "gift" -> Icons.Outlined.CardGiftcard
    "clothes" -> Icons.Outlined.Checkroom
    "alert" -> Icons.Outlined.PriorityHigh
    "work" -> Icons.Outlined.Work
    "salary", "income", "cash" -> Icons.Outlined.Payments
    "bonus" -> Icons.Outlined.EmojiEvents
    "interest", "reserve" -> Icons.Outlined.Savings
    "invest" -> Icons.Outlined.TrendingUp
    "savings" -> Icons.Outlined.Savings
    "refund" -> Icons.Outlined.Undo
    "business" -> Icons.Outlined.Store
    "loan" -> Icons.Outlined.AccountBalance
    "accounts" -> Icons.Outlined.CreditCard
    "property" -> Icons.Outlined.Store
    "limits" -> Icons.Outlined.TrackChanges
    "capital" -> Icons.Outlined.ShowChart
    "reports" -> Icons.Outlined.PieChart
    else -> Icons.Outlined.Label
}

@Composable
fun Glyph(icon: String, tint: Color, container: Color, size: Dp = 40.dp) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(container),
        contentAlignment = Alignment.Center,
    ) {
        Icon(iconFor(icon), contentDescription = null, tint = tint, modifier = Modifier.size(size * 0.5f))
    }
}

@Composable
fun PrimaryButton(text: String, modifier: Modifier = Modifier, icon: ImageVector? = null, onClick: () -> Unit) {
    val palette = LocalPalette.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(palette.button)
            .clickable(onClick = onClick)
            .padding(vertical = 16.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = palette.buttonInk, modifier = Modifier.padding(end = 8.dp).size(18.dp))
        }
        Text(text, color = palette.buttonInk, fontSize = 16.sp)
    }
}

@Composable
fun SoftButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val palette = LocalPalette.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(palette.card)
            .clickable(onClick = onClick)
            .padding(vertical = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = palette.ink, fontSize = 16.sp)
    }
}

@Composable
fun SectionTitle(title: String, action: String? = null, onAction: (() -> Unit)? = null) {
    val palette = LocalPalette.current
    Row(Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(title, color = palette.ink, fontSize = 18.sp)
        if (action != null && onAction != null) {
            Text(action, color = palette.muted, modifier = Modifier.clickable(onClick = onAction), fontSize = 14.sp)
        }
    }
}

@Composable
fun Initials(name: String, color: Long) {
    val letter = name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?"
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(CircleShape)
            .background(Color(color)),
        contentAlignment = Alignment.Center,
    ) {
        Text(letter, color = Color.White, fontSize = 13.sp, textAlign = TextAlign.Center)
    }
}

fun initialsColor(index: Int): Long = listOf(0xFF1B6B42, 0xFF8C2C60, 0xFF243E86, 0xFF8A4B12)[index % 4]

/** Короткие подписи плиток: одно или два целых слова, без переноса посередине. */
fun shortCategoryName(name: String): String = when (name) {
    "Мат. помощь и налоги" -> "Налоги"
    "Расходы на работу" -> "Работа"
    "Жильё и ЖКХ" -> "Жильё"
    "Внеплановые" -> "Внеплан."
    "Развлечения" -> "Досуг"
    "Прочий доход" -> "Прочий"
    "Животные" -> "Питомцы"
    "Платежи по кредиту" -> "Кредит"
    "Вывод с инвест.счета" -> "Инвест."
    "Возврат средств" -> "Возврат"
    else -> name
}

private val TileInk = Color(0xFF1A1816)

/** Одна строка без переноса внутри слова: кегль уменьшается, пока подпись не влезает. */
@Composable
fun FitLabel(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = TileInk,
    maxSp: Float = 13f,
    minSp: Float = 9f,
) {
    var size by remember(text) { mutableFloatStateOf(maxSp) }
    Text(
        text,
        color = color,
        fontSize = size.sp,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.Center,
        modifier = modifier.fillMaxWidth(),
        onTextLayout = { layout ->
            if (layout.didOverflowWidth && size > minSp) size = (size - 0.5f).coerceAtLeast(minSp)
        },
        style = TextStyle(
            fontWeight = FontWeight.Bold,
            hyphens = Hyphens.None,
            lineBreak = LineBreak.Simple,
            platformStyle = PlatformTextStyle(includeFontPadding = false),
        ),
    )
}
