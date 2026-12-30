package ru.familybudget.app.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import ru.familybudget.app.ui.theme.LocalPalette
import kotlin.math.roundToInt

internal fun onSwatch(color: Color) = if (color.luminance() > 0.35f) Color(0xFF142337) else Color.White

@Composable
internal fun ColorDialog(key: String, initial: Int, close: () -> Unit, apply: (Int) -> Unit) {
    val p = LocalPalette.current
    var choice by rememberSaveable { mutableIntStateOf(initial) }
    var custom by rememberSaveable { mutableStateOf(choice < 0) }
    var legacy by rememberSaveable { mutableStateOf(false) }
    val color = PaletteColors.colorFor(choice, p.dark)
    fun hex(value: Int) = "%06X".format(value and 0xffffff)
    var code by rememberSaveable { mutableStateOf(hex(color.toArgb())) }
    FullScreenEditDialog("Цвет", canSave = !custom || code.length == 6, onDismiss = close, onSave = { apply(choice) }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CategoryIconBadge(key, choice, size = 48.dp)
            Text("  #" + hex(color.toArgb()), color = p.ink)
            TextButton(onClick = { custom = !custom; code = hex(color.toArgb()) }) {
                Text(if (custom) "Палитра" else "Свой цвет", color = p.ink)
            }
        }
        if (custom) {
            OutlinedTextField(code, { input ->
                code = input.removePrefix("#").uppercase().filter { it in "0123456789ABCDEF" }.take(6)
                if (code.length == 6) choice = code.toInt(16) or 0xff000000.toInt()
            }, label = { Text("HEX · 6 символов") }, singleLine = true)
            listOf("Красный", "Зелёный", "Синий").forEachIndexed { index, label ->
                val shift = 16 - 8 * index
                val value = color.toArgb() shr shift and 255
                Text("$label · $value", color = p.ink)
                Slider(value.toFloat(), onValueChange = {
                    choice = (color.toArgb() and (255 shl shift).inv()) or (it.roundToInt() shl shift)
                    code = hex(choice)
                }, valueRange = 0f..255f)
            }
        } else {
            val indices: Iterable<Int> = if (legacy) 0..15 else PaletteColors.standard.indices.map { it + 16 }
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val cols = (maxWidth / 46.dp).toInt().coerceIn(3, 9)
                Column {
                    indices.chunked(cols).forEach { row ->
                        Row {
                            row.forEach { id ->
                                val swatch = PaletteColors.colorFor(id, p.dark)
                                Box(Modifier.weight(1f).height(50.dp).clickable { choice = id }
                                    .semantics { contentDescription = PaletteColors.names.getOrNull(id) ?: "Цвет ${id - 15}" },
                                    contentAlignment = Alignment.Center) {
                                    Box(Modifier.size(39.dp).clip(CircleShape).background(swatch),
                                        contentAlignment = Alignment.Center) {
                                        if (choice == id) Text("✓", color = onSwatch(swatch))
                                    }
                                }
                            }
                            repeat(cols - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
            TextButton(onClick = { legacy = !legacy }) {
                Text(if (legacy) "Основная палитра" else "Прежние цвета", color = p.ink)
            }
        }
    }
}
