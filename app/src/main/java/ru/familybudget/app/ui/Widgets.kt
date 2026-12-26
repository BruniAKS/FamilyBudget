package ru.familybudget.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.lerp
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import ru.familybudget.app.ui.theme.BudgetPalette
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.TextUnit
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import ru.familybudget.app.ui.theme.LocalPalette
import ru.familybudget.core.model.CapitalBucket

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
            .clip(MaterialTheme.shapes.medium)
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

/**
 * Текст, автоматически уменьшающий кегль до точного вписывания в ширину контейнера.
 * Размер вычисляется синхронно через rememberTextMeasurer ещё на первом кадре
 * (работает и в Paparazzi-тестах, и в рантайме).
 */
@Composable
fun AutoFitText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = LocalPalette.current.ink,
    maxFontSize: TextUnit = 14.sp,
    minFontSize: TextUnit = 8.5.sp,
    step: Float = 0.5f,
    fontWeight: FontWeight = FontWeight.Normal,
    maxLines: Int = 1,
    textAlign: TextAlign = TextAlign.Start,
    style: TextStyle = LocalTextStyle.current,
) {
    BoxWithConstraints(modifier) {
        val textMeasurer = rememberTextMeasurer()
        val density = LocalDensity.current
        val maxWidthPx = with(density) { maxWidth.toPx() }.toInt().coerceAtLeast(1)
        val words = text.split(Regex("\\s+")).filter { it.isNotEmpty() }
        var fontSize = maxFontSize
        while (fontSize > minFontSize) {
            val styleNow = style.copy(
                fontSize = fontSize,
                fontWeight = fontWeight,
                textAlign = textAlign,
                platformStyle = PlatformTextStyle(includeFontPadding = false),
            )
            val fits = if (maxLines == 1) {
                val layout = textMeasurer.measure(
                    text, styleNow,
                    softWrap = false,
                    maxLines = 1,
                    constraints = Constraints(maxWidth = maxWidthPx),
                )
                !layout.didOverflowWidth && layout.size.width <= maxWidthPx
            } else {
                val wordsFit = words.all { w ->
                    val wl = textMeasurer.measure(
                        w, styleNow,
                        softWrap = false,
                        maxLines = 1,
                        constraints = Constraints(maxWidth = maxWidthPx),
                    )
                    !wl.didOverflowWidth && wl.size.width <= maxWidthPx
                }
                val full = textMeasurer.measure(
                    text, styleNow,
                    softWrap = true,
                    maxLines = maxLines,
                    constraints = Constraints(maxWidth = maxWidthPx),
                )
                wordsFit && !full.didOverflowHeight && !full.didOverflowWidth && full.lineCount <= maxLines
            }
            if (fits) break
            fontSize = (fontSize.value - step).sp
        }
        if (fontSize < minFontSize) fontSize = minFontSize
        Text(
            text,
            color = color,
            fontSize = fontSize,
            fontWeight = fontWeight,
            maxLines = maxLines,
            softWrap = maxLines > 1,
            overflow = TextOverflow.Clip,
            textAlign = textAlign,
            modifier = if (textAlign == TextAlign.Center) Modifier.fillMaxWidth() else Modifier,
        )
    }
}

/** Одна строка без переноса внутри слова: кегль уменьшается, пока подпись не влезает. */
@Composable
fun FitLabel(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = TileInk,
    maxSp: Float = 13f,
    minSp: Float = 9f,
) {
    AutoFitText(
        text = text,
        modifier = modifier,
        color = color,
        maxFontSize = maxSp.sp,
        minFontSize = minSp.sp,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        textAlign = TextAlign.Center,
    )
}

/** Векторный значок категории/группы из IconCatalog, окрашенный цветом палитры. */
@Composable
fun CategoryIconBadge(
    iconKey: String?,
    colorIdx: Int?,
    isGroup: Boolean = false,
    size: Dp = 36.dp,
    modifier: Modifier = Modifier,
) {
    val color = PaletteColors.colorFor(colorIdx, LocalPalette.current.dark)
    val resId = IconCatalog.resFor(iconKey)
    val palette = LocalPalette.current
    val back = lerp(palette.card, color, if (palette.dark) 0.18f else 0.12f)
    val iconColor = readableTint(color, back, palette.ink)
    Box(modifier.size(size).clip(RoundedCornerShape(size * 0.3f)).background(back),
        contentAlignment = Alignment.Center) {
        Icon(painterResource(resId), contentDescription = null, tint = iconColor,
            modifier = Modifier.size(size * if (isGroup) 0.60f else 0.64f))
    }
}

/** Единая закреплённая шапка для всех экранов и диалогов редактирования: ✕ | Заголовок | 🗑 | ✓. */
@Composable
fun EditModalHeader(
    title: String,
    canSave: Boolean = true,
    onCancel: () -> Unit,
    onSave: () -> Unit,
    onDelete: (() -> Unit)? = null,
) {
    val palette = LocalPalette.current
    Column(Modifier.fillMaxWidth().background(palette.page)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onCancel) {
                Icon(Icons.Rounded.Close, contentDescription = "Отмена", tint = palette.ink)
            }
            Text(
                text = title,
                color = palette.ink,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f),
            )
            if (onDelete != null) {
                IconButton(onClick = onDelete) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Удалить", tint = palette.negative)
                }
            }
            IconButton(onClick = onSave, enabled = canSave) {
                Icon(
                    Icons.Rounded.Check,
                    contentDescription = "Сохранить",
                    tint = if (canSave) palette.positive else palette.muted.copy(alpha = 0.45f),
                )
            }
        }
        HorizontalDivider(color = palette.line)
    }
}

/** Полноэкранный диалог редактирования с закреплённой шапкой (✕ / 🗑 / ✓) и прокручиваемым телом. */
@Composable
fun FullScreenEditDialog(
    title: String,
    canSave: Boolean = true,
    onDismiss: () -> Unit,
    onSave: () -> Unit,
    onDelete: (() -> Unit)? = null,
    sidePanel: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val palette = LocalPalette.current
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        BoxWithConstraints(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding().padding(bottom = 24.dp)) {
          val side = sidePanel && canSplit(maxWidth.value, LocalDensity.current.fontScale)
          Column(Modifier.align(if (side) Alignment.CenterEnd else Alignment.Center)
              .widthIn(max = if (side) maxWidth / 2 else 580.dp).fillMaxWidth()
              .background(palette.page, RoundedCornerShape(22.dp))) {
            EditModalHeader(
                title = title,
                canSave = canSave,
                onCancel = onDismiss,
                onSave = onSave,
                onDelete = onDelete,
            )
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                content = content,
            )
          }
        }
    }
}

/** Переключатель корзины капитала (3 варианта: Денежные средства / Резервный фонд / Недвижимость). */
@Composable
fun CapitalBucketSelector(
    selected: CapitalBucket,
    onSelect: (CapitalBucket) -> Unit,
) {
    val palette = LocalPalette.current
    val options = listOf(
        CapitalBucket.CASH to "Денежные средства",
        CapitalBucket.RESERVE to "Резервный фонд",
        CapitalBucket.PROPERTY to "Недвижимость",
        CapitalBucket.MOVABLE to "Движимое имущество",
    )
    Column(Modifier.fillMaxWidth().padding(top = 12.dp)) {
        Text("Корзина капитала", color = palette.muted, fontSize = 13.sp, modifier = Modifier.padding(bottom = 6.dp))
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            options.forEach { (bucket, label) ->
                val isSel = bucket == selected
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (isSel) palette.button else palette.card)
                        .clickable { onSelect(bucket) }
                        .padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        label,
                        color = if (isSel) palette.buttonInk else palette.ink,
                        fontSize = 14.sp,
                        fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Normal,
                        modifier = Modifier.weight(1f),
                    )
                    if (isSel) {
                        Icon(
                            Icons.Rounded.Check,
                            contentDescription = null,
                            tint = palette.buttonInk,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}

/** Полноэкранный диалог выбора иконки и цвета: закреплённая шапка (✕ / ✓), закреплённая палитра, поиск и фильтры. */
@Composable
fun IconAndColorPickerDialog(
    initialIconKey: String,
    initialColorIdx: Int,
    onDismiss: () -> Unit,
    onConfirm: (iconKey: String, colorIdx: Int) -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        IconAndColorPickerBody(initialIconKey, initialColorIdx, onDismiss, onConfirm)
    }
}

@Composable
private fun RowScope.IconChipBox(
    iconKey: String,
    isSelected: Boolean,
    selectedColorValue: Color,
    palette: BudgetPalette,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .weight(1f)
            .height(48.dp)
            .semantics { selected = isSelected }
            .clip(RoundedCornerShape(14.dp))
            .background(if (isSelected) selectedColorValue.copy(alpha = 0.25f) else palette.card)
            .then(
                if (isSelected) Modifier.border(2.dp, selectedColorValue, RoundedCornerShape(14.dp))
                else Modifier
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(IconCatalog.resFor(iconKey)),
            contentDescription = IconCatalog.all.firstOrNull { it.key == iconKey }?.label ?: "Значок",
            tint = if (isSelected) selectedColorValue else palette.ink,
            modifier = Modifier.size(24.dp),
        )
    }
}

@Composable
fun IconAndColorPickerBody(
    initialIconKey: String,
    initialColorIdx: Int,
    onDismiss: () -> Unit,
    onConfirm: (iconKey: String, colorIdx: Int) -> Unit,
) {
    val palette = LocalPalette.current
    var selectedIcon by rememberSaveable { mutableStateOf(initialIconKey) }
    var selectedColor by rememberSaveable { mutableIntStateOf(initialColorIdx) }
    var query by rememberSaveable { mutableStateOf("") }
    var selectedSectionId by rememberSaveable { mutableStateOf<String?>(null) }
    val selectedColorValue = PaletteColors.colorFor(selectedColor, palette.dark)

    val isFiltered = selectedSectionId != null || query.isNotBlank()
    val filteredIcons = remember(query, selectedSectionId) {
        IconCatalog.search(query, selectedSectionId)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.page)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
    ) {
        EditModalHeader(
            title = "Иконка и цвет",
            canSave = true,
            onCancel = onDismiss,
            onSave = { onConfirm(selectedIcon, selectedColor) },
        )

        // Закреплённая строка палитры цветов + предпросмотр
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(palette.card)
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 10.dp)) {
                CategoryIconBadge(selectedIcon, selectedColor, size = 38.dp)
                Spacer(Modifier.width(12.dp))
                Text("Выберите цвет и иконку", color = palette.ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            }
            Column {
                val swatches = if (androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp < 416) 6 else 8
                (0 until 16).chunked(swatches).forEach { rowIdxs ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = if (rowIdxs.first() == 0) 8.dp else 0.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        rowIdxs.forEach { idx ->
                            val color = PaletteColors.colorFor(idx, palette.dark)
                            val isSelected = idx == selectedColor
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .semantics { selected = isSelected; contentDescription = PaletteColors.names.getOrNull(idx) ?: "Цвет" }
                                    .clickable { selectedColor = idx }
                                    .padding(horizontal = 3.dp, vertical = 7.dp)
                                    .clip(CircleShape)
                                    .background(color)
                                    .then(
                                        if (isSelected) Modifier.border(3.dp, palette.ink, CircleShape)
                                        else Modifier
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (isSelected) {
                                    Icon(
                                        Icons.Rounded.Check,
                                        contentDescription = PaletteColors.names.getOrNull(idx),
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        HorizontalDivider(color = palette.line)

        // Компактное поле поиска иконки
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            singleLine = true,
            placeholder = { Text("Поиск иконки...", color = palette.muted, fontSize = 14.sp) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { query = "" }) {
                        Icon(
                            Icons.Rounded.Close,
                            contentDescription = "Очистить поиск",
                            tint = palette.muted,
                        )
                    }
                }
            },
            shape = RoundedCornerShape(14.dp),
        )

        // Горизонтальный скролл чипов-фильтров разделов
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item(key = "chip_all") {
                val isSel = selectedSectionId == null
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(18.dp))
                        .background(if (isSel) palette.button else palette.card)
                        .border(
                            width = if (isSel) 0.dp else 1.dp,
                            color = if (isSel) Color.Transparent else palette.line,
                            shape = RoundedCornerShape(18.dp),
                        )
                        .clickable { selectedSectionId = null }
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        "Все",
                        color = if (isSel) palette.buttonInk else palette.ink,
                        fontSize = 13.sp,
                        fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Normal,
                    )
                }
            }
            items(IconCatalog.sections, key = { "chip_${it.id}" }) { sec ->
                val isSel = selectedSectionId == sec.id
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(18.dp))
                        .background(if (isSel) palette.button else palette.card)
                        .border(
                            width = if (isSel) 0.dp else 1.dp,
                            color = if (isSel) Color.Transparent else palette.line,
                            shape = RoundedCornerShape(18.dp),
                        )
                        .clickable { selectedSectionId = if (isSel) null else sec.id }
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        sec.title,
                        color = if (isSel) palette.buttonInk else palette.ink,
                        fontSize = 13.sp,
                        fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Normal,
                    )
                }
            }
        }

        // Прокручиваемая сетка иконок
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 96.dp),
        ) {
            if (isFiltered) {
                if (filteredIcons.isEmpty()) {
                    item(key = "empty") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 32.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("Ничего не найдено", color = palette.muted, fontSize = 14.sp)
                        }
                    }
                } else {
                    val rows = filteredIcons.chunked(5)
                    rows.forEachIndexed { rowIdx, rowIcons ->
                        item(key = "frow_$rowIdx") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 8.dp, top = if (rowIdx == 0) 12.dp else 0.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                rowIcons.forEach { item ->
                                    IconChipBox(
                                        iconKey = item.key,
                                        isSelected = item.key == selectedIcon,
                                        selectedColorValue = selectedColorValue,
                                        palette = palette,
                                        onClick = { selectedIcon = item.key },
                                    )
                                }
                                repeat(5 - rowIcons.size) {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            } else {
                IconCatalog.sections.forEach { section ->
                    item(key = "hdr_${section.id}") {
                        Text(
                            text = section.title,
                            color = palette.muted,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(top = 14.dp, bottom = 8.dp),
                        )
                    }
                    val rows = section.items.chunked(5)
                    rows.forEachIndexed { rowIdx, rowIcons ->
                        item(key = "row_${section.id}_$rowIdx") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                rowIcons.forEach { item ->
                                    IconChipBox(
                                        iconKey = item.key,
                                        isSelected = item.key == selectedIcon,
                                        selectedColorValue = selectedColorValue,
                                        palette = palette,
                                        onClick = { selectedIcon = item.key },
                                    )
                                }
                                repeat(5 - rowIcons.size) {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
            item(key = "bottom_pad") { Spacer(Modifier.height(24.dp)) }
        }
    }
}

internal fun readableTint(tint: Color, surface: Color, fallback: Color): Color {
    val bg = surface.luminance()
    for (step in 0..10) {
        val candidate = lerp(tint, fallback, step / 10f)
        val fg = candidate.luminance()
        if ((maxOf(bg, fg) + 0.05f) / (minOf(bg, fg) + 0.05f) >= 3.1f) return candidate
    }
    return fallback
}
