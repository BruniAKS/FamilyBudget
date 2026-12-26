package ru.familybudget.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.*
import androidx.compose.ui.unit.dp
import ru.familybudget.app.ui.theme.LocalPalette
import ru.familybudget.core.money.Kopecks
import ru.familybudget.core.money.formatRub

@Composable
internal fun FinanceField(label: String, raw: String, numeric: Boolean = false, hint: String = "Указать",
                         onChange: (String) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    val palette = LocalPalette.current
    val display = if (numeric && label.contains("₽")) exactAmount(raw)?.let { Kopecks(it).formatRub() } else null
    Column(Modifier.fillMaxWidth().padding(bottom = 3.dp).background(palette.card, RoundedCornerShape(14.dp))) {
        EditRow(label.removeSuffix(", ₽"), display ?: raw.ifBlank { hint }) { open = true }
    }
    if (!open) return
    val focus = remember { FocusRequester() }
    var text by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        val start = if (numeric && exactAmount(raw) == 0L) "" else raw
        mutableStateOf(TextFieldValue(start, androidx.compose.ui.text.TextRange(0, start.length)))
    }
    val valid = !numeric || text.text.isBlank() || exactAmount(text.text) != null
    fun accept() {
        if (!valid) return
        onChange(text.text.trim())
        open = false
    }
    FullScreenEditDialog(label, valid, { open = false }, { accept() }) {
        OutlinedTextField(text, { text = it }, singleLine = true,
            modifier = Modifier.fillMaxWidth().focusRequester(focus),
            placeholder = { Text(if (numeric) "0" else hint) },
            isError = !valid,
            keyboardOptions = KeyboardOptions(keyboardType = if (numeric) KeyboardType.Decimal else KeyboardType.Text,
                imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { accept() }))
        if (!valid) Text("Введите число с точностью до сотых", color = palette.negative)
        LaunchedEffect(Unit) { focus.requestFocus() }
    }
}
